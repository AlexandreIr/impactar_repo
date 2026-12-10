package br.com.impactar.notification;

public enum EmailStatus {
    PENDING,
    SENDING,
    SENT,
    FAILED,
    /** Não precisa mais ser enviado (substituído por outro, usuário inativo...). */
    CANCELLED
}
