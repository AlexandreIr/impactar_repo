package br.com.impactar.notification;

/** Mensagem pronta para envio por qualquer provedor. attachment pode ser null. */
public record OutgoingEmail(
        String to,
        String subject,
        String html,
        String text,
        Attachment attachment
) {

    /** Arquivo anexado ao e-mail (ex.: certificado em PDF). */
    public record Attachment(String fileName, byte[] content, String contentType) {
    }
}
