package br.com.impactar.invite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.notification.EmailCancelledException;
import br.com.impactar.notification.EmailContentProvider;
import br.com.impactar.notification.EmailKind;
import br.com.impactar.notification.EmailOutbox;
import br.com.impactar.notification.EmailService;
import br.com.impactar.notification.OutgoingEmail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;

/**
 * E-mails do cadastro por convite, na prioridade 1 (a mesma do reset de senha).
 * O link de confirmação é gerado no envio e nunca fica guardado na fila; cada tentativa gera um novo.
 */
@Component
public class SignupMailer implements EmailContentProvider {

    static final Duration LINK_VALIDITY = Duration.ofHours(24);

    private static final String SUBJECT = "Confirme seu cadastro na plataforma impactar";
    private static final String BUTTON =
            "background:#111827;color:#ffffff;padding:10px 18px;border-radius:6px;text-decoration:none";

    private final EmailService emailService;
    private final SignupRequestRepository repository;
    private final InviteLinkRepository inviteRepository;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final String frontendUrl;

    public SignupMailer(EmailService emailService,
                        SignupRequestRepository repository,
                        InviteLinkRepository inviteRepository,
                        PlatformTransactionManager transactionManager,
                        Clock clock,
                        @Value("${app.frontend-url}") String frontendUrl) {
        this.emailService = emailService;
        this.repository = repository;
        this.inviteRepository = inviteRepository;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    public void queueConfirmation(SignupRequest request) {
        emailService.enqueueGenerated(EmailKind.SIGNUP_CONFIRMATION, request.getEmail(), SUBJECT, request.getId());
    }

    /** E-mail que já tem conta: a tela responde igual, e só o dono do e-mail fica sabendo. */
    public void queueExistingAccount(String email) {
        String url = frontendUrl + "/esqueci-senha";
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;color:#1f2937">
                  <h2 style="margin:0 0 16px">Você já tem uma conta</h2>
                  <p>Recebemos um cadastro na plataforma impactar com este e-mail, mas ele já tem uma conta. Nada foi alterado.</p>
                  <p>Para entrar, use a sua senha atual. Se não lembra dela, crie uma nova:</p>
                  <p style="margin:24px 0"><a href="%s" style="%s">Esqueci minha senha</a></p>
                  <p style="font-size:12px;color:#6b7280">Se não foi você, ignore este e-mail. Se não conseguir entrar, fale com a administração.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(url), BUTTON);
        String text = """
                Você já tem uma conta

                Recebemos um cadastro na plataforma impactar com este e-mail, mas ele já tem uma conta. Nada foi alterado.
                Para entrar, use a sua senha atual. Se não lembra dela, crie uma nova:

                %s

                Se não foi você, ignore este e-mail. Se não conseguir entrar, fale com a administração.
                """.formatted(url);
        emailService.enqueue(EmailKind.SIGNUP_EXISTING_ACCOUNT, email, "Você já tem uma conta na plataforma impactar",
                html, text);
    }

    @Override
    public Set<EmailKind> kinds() {
        return EnumSet.of(EmailKind.SIGNUP_CONFIRMATION);
    }

    @Override
    public OutgoingEmail build(EmailOutbox email) {
        String rawToken = ResetTokens.generate();
        String name = transaction.execute(status -> {
            Instant now = clock.instant();
            SignupRequest request = repository.findById(email.getRefId())
                    .orElseThrow(() -> new EmailCancelledException("Cadastro confirmado, substituído ou expirado."));
            if (inviteRepository.findById(request.getInviteId()).filter(invite -> invite.isUsable(now)).isEmpty()) {
                throw new EmailCancelledException("Convite não está mais ativo.");
            }
            request.renewToken(ResetTokens.hash(rawToken), now.plus(LINK_VALIDITY));
            return request.getName();
        });

        String link = frontendUrl + "/convite/confirmar?token=" + rawToken;
        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;color:#1f2937">
                  <h2 style="margin:0 0 16px">Olá, %s!</h2>
                  <p>Falta só confirmar o seu e-mail para criar a sua conta na plataforma impactar.</p>
                  <p style="margin:24px 0"><a href="%s" style="%s">Confirmar cadastro</a></p>
                  <p>O link é válido por <strong>24 horas</strong>. Se você recebeu mais de um, use o mais recente.</p>
                  <p style="font-size:12px;color:#6b7280">Se você não fez este cadastro, ignore este e-mail: nenhuma conta será criada.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(name), HtmlUtils.htmlEscape(link), BUTTON);
        String text = """
                Olá, %s!

                Falta só confirmar o seu e-mail para criar a sua conta na plataforma impactar.
                Acesse o link abaixo (válido por 24 horas; se recebeu mais de um, use o mais recente):

                %s

                Se você não fez este cadastro, ignore este e-mail: nenhuma conta será criada.
                """.formatted(name, link);
        return new OutgoingEmail(email.getToEmail(), email.getSubject(), html, text, null);
    }
}
