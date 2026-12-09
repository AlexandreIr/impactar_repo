package br.com.impactar.notification;

/**
 * O e-mail não deve mais ser enviado (usuário removido/inativo, certificado inexistente...).
 * O job marca a linha como CANCELLED, sem novas tentativas.
 */
public class EmailCancelledException extends RuntimeException {

    public EmailCancelledException(String reason) {
        super(reason);
    }
}
