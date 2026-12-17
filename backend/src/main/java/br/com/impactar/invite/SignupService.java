package br.com.impactar.invite;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.invite.dto.ConfirmSignupResponse;
import br.com.impactar.invite.dto.SignupForm;
import br.com.impactar.organization.School;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.Text;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cadastro de professores por convite (S3-04, D8, D9).
 *
 * - A resposta do cadastro é a mesma para e-mail novo e já cadastrado; a diferença vai só no e-mail.
 * - A conta nasce na confirmação do e-mail, sempre como ALUNO, e só aí o uso do convite é contado.
 * - Logs sem nome nem e-mail: só o id do convite.
 */
@Service
public class SignupService {

    private static final Logger log = LoggerFactory.getLogger(SignupService.class);
    private static final String INVALID_LINK = "Link inválido ou expirado.";

    private final InviteService inviteService;
    private final InviteLinkRepository inviteRepository;
    private final SignupRequestRepository repository;
    private final UserRepository userRepository;
    private final SchoolRepository schoolRepository;
    private final PasswordEncoder passwordEncoder;
    private final SignupMailer mailer;
    private final Clock clock;

    public SignupService(InviteService inviteService,
                         InviteLinkRepository inviteRepository,
                         SignupRequestRepository repository,
                         UserRepository userRepository,
                         SchoolRepository schoolRepository,
                         PasswordEncoder passwordEncoder,
                         SignupMailer mailer,
                         Clock clock) {
        this.inviteService = inviteService;
        this.inviteRepository = inviteRepository;
        this.repository = repository;
        this.userRepository = userRepository;
        this.schoolRepository = schoolRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailer = mailer;
        this.clock = clock;
    }

    @Transactional
    public void signup(String rawInviteToken, SignupForm form) {
        InviteLink invite = inviteService.findUsable(rawInviteToken);
        String email = User.normalizeEmail(form.email());
        if (!invite.acceptsEmail(email)) {
            throw ApiException.badRequest("Este convite só aceita e-mails @" + invite.getAllowedEmailDomain() + ".");
        }
        School school = findAllowedSchool(invite, form.schoolId());

        // Antes da consulta do e-mail: o BCrypt leva o mesmo tempo exista ou não a conta
        String passwordHash = passwordEncoder.encode(form.password());

        if (userRepository.existsByEmail(email)) {
            mailer.queueExistingAccount(email);
            return;
        }

        // Vale o último cadastro: links enviados antes para este e-mail deixam de funcionar
        repository.deleteByEmail(email);
        Instant now = clock.instant();
        SignupRequest request = repository.save(new SignupRequest(
                invite.getId(), form.name().trim(), email, Text.trimToNull(form.functionalId()), school.getId(),
                passwordHash,
                ResetTokens.hash(ResetTokens.generate()),   // o link de verdade é gerado no envio
                now, now.plus(SignupMailer.LINK_VALIDITY)));
        mailer.queueConfirmation(request);
        log.info("Cadastro recebido pelo convite {}", invite.getId());
    }

    @Transactional
    public ConfirmSignupResponse confirm(String rawToken) {
        Instant now = clock.instant();
        SignupRequest request = repository.findForUpdate(ResetTokens.hash(rawToken.trim()))
                .filter(found -> !found.isExpired(now))
                .filter(found -> !userRepository.existsByEmail(found.getEmail()))
                .orElseThrow(() -> ApiException.badRequest(INVALID_LINK));

        if (inviteRepository.claimUse(request.getInviteId(), now) == 0) {
            throw ApiException.badRequest(INVALID_LINK);
        }

        String functionalId = request.getFunctionalId();
        boolean functionalIdTaken = functionalId != null && userRepository.existsByFunctionalId(functionalId);

        User user = new User(request.getName(), request.getEmail(), request.getPasswordHash(), Role.STUDENT);
        user.changePassword(request.getPasswordHash());   // senha escolhida por ele: sem troca obrigatória
        user.setFunctionalId(functionalIdTaken ? null : functionalId);
        user.setSchool(findSchool(request.getSchoolId()));
        user.setInviteId(request.getInviteId());
        userRepository.saveAndFlush(user);
        repository.delete(request);

        log.info("Conta criada pelo convite {}", request.getInviteId());
        return new ConfirmSignupResponse(functionalIdTaken);
    }

    /** Todo dia, 4h em São Paulo: apaga cadastros não confirmados. */
    @Scheduled(cron = "${app.signup.purge-cron:0 0 4 * * *}", zone = "America/Sao_Paulo")
    @Transactional
    public void purgeExpired() {
        int deleted = repository.deleteExpiredBefore(clock.instant());
        log.info("Cadastros por convite: {} não confirmado(s) removido(s)", deleted);
    }

    /** A escola vem do navegador: conferida de novo contra a diretoria do convite. */
    private School findAllowedSchool(InviteLink invite, UUID schoolId) {
        return schoolRepository.findById(schoolId)
                .filter(school -> invite.getDirectorate() == null
                        || invite.getDirectorate().getId().equals(school.getDirectorate().getId()))
                .orElseThrow(() -> ApiException.badRequest("Selecione uma escola da lista."));
    }

    /** null se a escola foi excluída entre o cadastro e a confirmação. */
    private School findSchool(UUID schoolId) {
        return schoolId == null ? null : schoolRepository.findById(schoolId).orElse(null);
    }
}
