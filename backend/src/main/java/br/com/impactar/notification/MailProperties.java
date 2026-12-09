package br.com.impactar.notification;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(
        String fromName,
        BrevoApi brevo,
        SmtpAccount gmail,
        /** false: e-mails entram na fila, mas o job não envia (dev/testes). */
        @DefaultValue("true") boolean enabled,
        @DefaultValue("300") int dailyLimit,
        /** Parte da cota diária que só a prioridade 1 (reset de senha) pode usar. */
        @DefaultValue("50") int reservedHighPriority,
        /** Teto diário dos e-mails de massa (boas-vindas). */
        @DefaultValue("200") int bulkDailyLimit,
        @DefaultValue("20") int batchSize,
        @DefaultValue("5") int maxAttempts,
        /** Espera após a 1ª, 2ª, ... falha. */
        @DefaultValue({"1m", "5m", "15m", "60m"}) List<Duration> retryBackoff,
        /** SENDING há mais que isso: a instância caiu; volta para PENDING. */
        @DefaultValue("10m") Duration stuckAfter,
        /** SENT/FAILED/CANCELLED mais antigos que isso são apagados. */
        @DefaultValue("90d") Duration retention
) {

    public DailyQuota quota() {
        return new DailyQuota(dailyLimit, reservedHighPriority, bulkDailyLimit);
    }

    /** API HTTP do Brevo (transacional). */
    public record BrevoApi(String baseUrl, String apiKey, String from) {

        public boolean isConfigured() {
            return notBlank(baseUrl) && notBlank(apiKey) && notBlank(from);
        }
    }

    public record SmtpAccount(String host, int port, String username, String password, String from) {

        public boolean isConfigured() {
            return notBlank(host) && notBlank(username) && notBlank(password) && notBlank(from);
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
