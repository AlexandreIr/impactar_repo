package br.com.impactar.user;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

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

    public UserAdminService(UserRepository userRepository,
                            PasswordEncoder passwordEncoder,
                            TemporaryPasswordGenerator passwordGenerator,
                            CredentialsMailer credentialsMailer,
                            RefreshTokenService refreshTokenService,
                            SchoolRepository schoolRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.credentialsMailer = credentialsMailer;
        this.refreshTokenService = refreshTokenService;
        this.schoolRepository = schoolRepository;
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
        user.setFunctionalId(functionalId);
        user.setSchool(findSchool(request.schoolId()));

        user.setName(request.name().trim());
        user.setRole(request.role());
        user.setActive(request.active());

        // Desativado: nenhuma sessão é renovada (o JWT atual vale por até 15 min)
        if (deactivated) {
            refreshTokenService.revokeAll(user.getId());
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

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Usuário não encontrado."));
    }
}
