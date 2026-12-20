package br.com.impactar.user;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.audit.Changes;
import br.com.impactar.auth.TemporaryPasswordGenerator;
import br.com.impactar.auth.session.RefreshTokenService;
import br.com.impactar.notification.CredentialsMailer;
import br.com.impactar.organization.School;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.PageResponse;
import br.com.impactar.user.dto.CreateUserRequest;
import br.com.impactar.user.dto.UpdateUserRequest;
import br.com.impactar.user.dto.UserResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestão de usuários pelo admin.
 *
 * E-mails de acesso entram na fila (S1-09): criar ou reenviar acesso não falha por causa do e-mail.
 * Eventos de segurança derrubam as sessões abertas (S1-03): desativação e reenvio de acesso.
 */
@Service
public class UserAdminService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final String FUNCTIONAL_ID_TAKEN = "Este ID funcional já pertence a outro usuário.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final CredentialsMailer credentialsMailer;
    private final RefreshTokenService refreshTokenService;
    private final SchoolRepository schoolRepository;
    private final AuditLog auditLog;

    public UserAdminService(UserRepository userRepository,
                            PasswordEncoder passwordEncoder,
                            TemporaryPasswordGenerator passwordGenerator,
                            CredentialsMailer credentialsMailer,
                            RefreshTokenService refreshTokenService,
                            SchoolRepository schoolRepository,
                            AuditLog auditLog) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.credentialsMailer = credentialsMailer;
        this.refreshTokenService = refreshTokenService;
        this.schoolRepository = schoolRepository;
        this.auditLog = auditLog;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String search, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by("name").ascending());

        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        Page<User> result = term.isEmpty()
                ? userRepository.findAll(pageable)
                : userRepository.search(term, pageable);

        return PageResponse.from(result.map(UserResponse::from));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = User.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Já existe um usuário com este e-mail.");
        }

        String functionalId = blankToNull(request.functionalId());
        if (functionalId != null && userRepository.existsByFunctionalId(functionalId)) {
            throw ApiException.conflict(FUNCTIONAL_ID_TAKEN);
        }

        // Senha inutilizável até o e-mail sair: a provisória é gerada no envio (CredentialsMailer)
        User newUser = new User(request.name().trim(), email, unusablePasswordHash(), request.role());
        newUser.setFunctionalId(functionalId);
        newUser.setSchool(findSchool(request.schoolId()));
        User user = userRepository.saveAndFlush(newUser);

        credentialsMailer.queueWelcome(user);
        auditLog.recordUser(AuditAction.USER_CREATED, user.getId(), "Perfil: " + label(user.getRole()));
        return UserResponse.from(user);
    }

    /**
     * Criação em lote (importação CSV, S2-02). Mesma regra do create: senha inutilizável + boas-vindas
     * na fila (prioridade 5, teto diário). Um único hash inutilizável para o lote: BCrypt por usuário
     * levaria dezenas de segundos para 500 contas. Quem chama já validou e-mails e IDs funcionais.
     */
    @Transactional
    public List<User> createImported(List<NewUserData> drafts) {
        if (drafts.isEmpty()) {
            return List.of();
        }
        String unusable = unusablePasswordHash();
        List<User> users = drafts.stream().map(draft -> {
            User user = new User(draft.name(), draft.email(), unusable, draft.role());
            user.setFunctionalId(draft.functionalId());
            user.setSchool(draft.school());
            return user;
        }).toList();

        List<User> saved = userRepository.saveAll(users);
        saved.forEach(credentialsMailer::queueWelcomeForNewUser);
        return saved;
    }

    @Transactional
    public UserResponse update(UUID userId, UpdateUserRequest request, UUID currentAdminId) {
        User user = findUser(userId);

        if (currentAdminId.equals(user.getId())) {
            if (!request.active()) {
                throw ApiException.badRequest("Você não pode desativar o próprio usuário.");
            }
            if (request.role() != Role.ADMIN) {
                throw ApiException.badRequest("Você não pode remover o próprio perfil de administrador.");
            }
        }

        boolean deactivated = user.isActive() && !request.active();

        String functionalId = blankToNull(request.functionalId());
        if (functionalId != null && userRepository.existsByFunctionalIdAndIdNot(functionalId, user.getId())) {
            throw ApiException.conflict(FUNCTIONAL_ID_TAKEN);
        }
        School school = findSchool(request.schoolId());
        String name = request.name().trim();
        Changes changes = new Changes()
                .add("nome", user.getName(), name)
                .addWithValues("perfil", label(user.getRole()), label(request.role()))
                .addWithValues("conta", accountLabel(user.isActive()), accountLabel(request.active()))
                .add("ID funcional", user.getFunctionalId(), functionalId)
                .add("escola", schoolId(user.getSchool()), schoolId(school));

        user.setFunctionalId(functionalId);
        user.setSchool(school);
        user.setName(name);
        user.setRole(request.role());
        user.setActive(request.active());

        // Desativado: perde o acesso na hora, em todos os dispositivos
        if (deactivated) {
            refreshTokenService.revokeAll(user.getId());
        }
        if (!changes.isEmpty()) {
            auditLog.recordUser(AuditAction.USER_UPDATED, user.getId(), changes.toString());
        }
        return UserResponse.from(user);
    }

    @Transactional
    public void resetPassword(UUID userId) {
        User user = findUser(userId);
        if (!user.isActive()) {
            throw ApiException.badRequest("Ative o usuário antes de reenviar o acesso.");
        }

        // A senha atual deixa de valer agora; a nova provisória chega por e-mail
        user.resetPassword(unusablePasswordHash());
        refreshTokenService.revokeAll(user.getId());
        credentialsMailer.queueAccessReset(user);
        auditLog.recordUser(AuditAction.USER_ACCESS_RESET, user.getId(), null);
    }

    /** Hash de uma senha aleatória descartada: ninguém consegue entrar com ela. */
    private String unusablePasswordHash() {
        return passwordEncoder.encode(passwordGenerator.generate() + passwordGenerator.generate());
    }

    private School findSchool(UUID schoolId) {
        if (schoolId == null) {
            return null;
        }
        return schoolRepository.findById(schoolId)
                .orElseThrow(() -> ApiException.badRequest("Escola não encontrada."));
    }

    private static UUID schoolId(School school) {
        return school == null ? null : school.getId();
    }

    private static String accountLabel(boolean active) {
        return active ? "ativa" : "desativada";
    }

    private static String label(Role role) {
        return switch (role) {
            case ADMIN -> "Administrador";
            case INSTRUCTOR -> "Instrutor";
            case STUDENT -> "Aluno";
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private User findUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Usuário não encontrado."));
        if (userRepository.isAnonymized(userId)) {
            throw ApiException.conflict("Os dados deste usuário foram anonimizados a pedido dele (LGPD).");
        }
        return user;
    }
}
