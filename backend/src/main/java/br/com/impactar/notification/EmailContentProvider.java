package br.com.impactar.notification;

import java.util.Set;

/**
 * Monta, na hora do envio, os e-mails com {@link EmailKind#generated()} = true.
 * Lança {@link EmailCancelledException} quando o e-mail não faz mais sentido.
 */
public interface EmailContentProvider {

    Set<EmailKind> kinds();

    OutgoingEmail build(EmailOutbox email);
}
