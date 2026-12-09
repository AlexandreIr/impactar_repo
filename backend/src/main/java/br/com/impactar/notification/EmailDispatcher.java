package br.com.impactar.notification;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Envio com fallback: tenta cada provedor na ordem (Brevo API -> Gmail SMTP) até um funcionar.
 * Uso exclusivo do {@link EmailOutboxProcessor}: o resto do sistema só enfileira (EmailService).
 * Criado em MailConfig com os provedores que têm credenciais.
 */
public class EmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);

    private final List<MailTransport> transports;

    public EmailDispatcher(List<MailTransport> transports) {
        this.transports = List.copyOf(transports);
        if (this.transports.isEmpty()) {
            log.warn("Nenhum provedor de e-mail configurado: e-mails não serão enviados.");
        } else {
            log.info("Provedores de e-mail, em ordem: {}",
                    this.transports.stream().map(MailTransport::name).toList());
        }
    }

    /** Retorna o nome do provedor que entregou. Sem destinatário nos logs (LGPD). */
    public String dispatch(OutgoingEmail email) {
        RuntimeException lastError = null;

        for (MailTransport transport : transports) {
            try {
                transport.send(email);
                return transport.name();
            } catch (RuntimeException ex) {
                lastError = ex;
                log.warn("Falha ao enviar e-mail via {}: {}", transport.name(), EmailErrors.describe(ex));
            }
        }

        throw new EmailDeliveryException(
                transports.isEmpty() ? "Nenhum provedor de e-mail configurado" : "Todos os provedores falharam",
                lastError);
    }
}
