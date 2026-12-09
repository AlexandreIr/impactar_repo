package br.com.impactar.notification;

/** Nenhum provedor conseguiu entregar a mensagem (o job reagenda a tentativa). */
public class EmailDeliveryException extends RuntimeException {

    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
