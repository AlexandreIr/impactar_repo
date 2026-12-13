package br.com.impactar.ratelimit;

import java.time.Duration;

/** Limite atingido: vira 429 com Retry-After (GlobalExceptionHandler e RateLimitFilter). */
public class RateLimitExceededException extends RuntimeException {

    private final Duration retryAfter;

    public RateLimitExceededException(Duration retryAfter) {
        super(message(retryAfter));
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }

    /** Segundos para o header Retry-After (mínimo 1). */
    public long getRetryAfterSeconds() {
        return Math.max(1, (retryAfter.toMillis() + 999) / 1000);
    }

    private static String message(Duration retryAfter) {
        long minutes = Math.max(1, (retryAfter.toSeconds() + 59) / 60);
        return minutes == 1
                ? "Muitas tentativas. Aguarde 1 minuto e tente novamente."
                : "Muitas tentativas. Aguarde " + minutes + " minutos e tente novamente.";
    }
}
