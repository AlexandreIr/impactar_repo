package br.com.impactar.notification;

import java.util.EnumSet;
import java.util.Set;

import br.com.impactar.auth.TemporaryPasswordGenerator;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.HtmlUtils;

/**
 * E-mails com login e senha provisória (boas-vindas e reenvio de acesso).
 *
 * A senha NÃO passa pela fila: quem chama já deixa a conta com uma senha inutilizável, e este
 * provider gera a senha provisória na hora do envio, grava o hash e monta o e-mail.
 * Cada tentativa gera uma senha nova; vale a do último e-mail recebido.
 */
@Component
public class CredentialsMailer implements EmailContentProvider {

    private static final String WELCOME_SUBJECT = "Seu acesso à plataforma impactar";
    private static final Set<EmailKind> KINDS = EnumSet.of(EmailKind.CREDENTIALS_WELCOME, EmailKind.CREDENTIALS_RESET);

    private final EmailService emailService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final TransactionTemplate transaction;
    private final String loginUrl;

    public CredentialsMailer(EmailService emailService,
                             UserRepository userRepository,
                             PasswordEncoder passwordEncoder,
                             TemporaryPasswordGenerator passwordGenerator,
                             PlatformTransactionManager transactionManager,
                             @Value("${app.frontend-url}") String frontendUrl) {
        this.emailService = emailService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.transaction = new TransactionTemplate(transactionManager);
        this.loginUrl = frontendUrl.replaceAll("/+$", "") + "/login";
    }

    /** Conta nova. Prioridade 5 (massa): teto diário próprio. */
    public void queueWelcome(User user) {
        queue(user, EmailKind.CREDENTIALS_WELCOME, WELCOME_SUBJECT);
    }

    /** Conta recém-criada em lote (importação): não há envio anterior para cancelar, economiza uma consulta. */
    public void queueWelcomeForNewUser(User user) {
        emailService.enqueueGenerated(EmailKind.CREDENTIALS_WELCOME, user.getEmail(), WELCOME_SUBJECT, user.getId());
    }

    /** "Reenviar acesso" do admin. Prioridade 2: passa na frente da carga em massa. */
    public void queueAccessReset(User user) {
        queue(user, EmailKind.CREDENTIALS_RESET, "Nova senha provisória — impactar");
    }

    /** Só o último pedido vale: um e-mail pendente antigo trocaria a senha do e-mail novo. */
    private void queue(User user, EmailKind kind, String subject) {
        emailService.cancelPending(user.getId(), KINDS, "Substituído por um novo envio de acesso.");
        emailService.enqueueGenerated(kind, user.getEmail(), subject, user.getId());
    }

    @Override
    public Set<EmailKind> kinds() {
        return KINDS;
    }

    @Override
    public OutgoingEmail build(EmailOutbox email) {
        String temporaryPassword = passwordGenerator.generate();
        User user = transaction.execute(status -> {
            User found = userRepository.findById(email.getRefId())
                    .orElseThrow(() -> new EmailCancelledException("Usuário removido."));
            if (!found.isActive()) {
                throw new EmailCancelledException("Usuário inativo.");
            }
            if (!found.isMustChangePassword()) {
                // Ex.: usou "esqueci minha senha" enquanto as boas-vindas esperavam a cota
                throw new EmailCancelledException("Usuário já definiu a própria senha.");
            }
            found.resetPassword(passwordEncoder.encode(temporaryPassword));
            return found;
        });

        String intro = email.getKind() == EmailKind.CREDENTIALS_WELCOME
                ? "Sua conta na plataforma impactar foi criada pela administração."
                : "A administração gerou uma nova senha provisória para a sua conta.";
        return render(user, temporaryPassword, email.getSubject(), intro);
    }

    private OutgoingEmail render(User user, String temporaryPassword, String subject, String intro) {
        String name = HtmlUtils.htmlEscape(user.getName());
        String login = HtmlUtils.htmlEscape(user.getEmail());
        String password = HtmlUtils.htmlEscape(temporaryPassword);
        String url = HtmlUtils.htmlEscape(loginUrl);

        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:520px;margin:0 auto;color:#1f2937">
                  <h2 style="margin:0 0 16px">Olá, %s!</h2>
                  <p>%s</p>
                  <table style="margin:16px 0;border-collapse:collapse">
                    <tr><td style="padding:4px 12px 4px 0;color:#6b7280">Login</td><td><strong>%s</strong></td></tr>
                    <tr><td style="padding:4px 12px 4px 0;color:#6b7280">Senha provisória</td>
                        <td><code style="font-size:16px;background:#f3f4f6;padding:2px 6px;border-radius:4px">%s</code></td></tr>
                  </table>
                  <p>No primeiro acesso você precisará criar uma nova senha.</p>
                  <p style="margin:24px 0">
                    <a href="%s" style="background:#111827;color:#ffffff;padding:10px 18px;border-radius:6px;text-decoration:none">Acessar a plataforma</a>
                  </p>
                  <p style="font-size:12px;color:#6b7280">Se você recebeu mais de um e-mail de acesso, use a senha do mais recente.</p>
                  <p style="font-size:12px;color:#6b7280">Se você não esperava este e-mail, ignore-o.</p>
                </div>
                """.formatted(name, intro, login, password, url);

        String text = """
                Olá, %s!

                %s

                Login: %s
                Senha provisória: %s

                No primeiro acesso você precisará criar uma nova senha.
                Acesse: %s

                Se você recebeu mais de um e-mail de acesso, use a senha do mais recente.
                """.formatted(user.getName(), intro, user.getEmail(), temporaryPassword, loginUrl);

        return new OutgoingEmail(user.getEmail(), subject, html, text, null);
    }
}
