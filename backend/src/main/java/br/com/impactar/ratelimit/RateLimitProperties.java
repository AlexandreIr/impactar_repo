package br.com.impactar.ratelimit;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Limites das rotas públicas: autenticação (S1-08) e cadastro por convite (S3-04).
 *
 * Por IP: folgados, porque professores de uma mesma escola saem pelo mesmo IP (NAT).
 * Por e-mail: estritos; é a proteção principal contra força bruta.
 */
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        /** De onde vem o IP do cliente. Render + Vercel: FIRST_FORWARDED. */
        @DefaultValue("FIRST_FORWARDED") ClientIpStrategy clientIp,
        @DefaultValue("60/1m") Limit loginPerIp,
        @DefaultValue("5/15m") Limit loginPerEmail,
        @DefaultValue("30/1h") Limit forgotPasswordPerIp,
        @DefaultValue("3/1h") Limit forgotPasswordPerEmail,
        @DefaultValue("30/1h") Limit resetPasswordPerIp,
        @DefaultValue("120/1m") Limit refreshPerIp,
        @DefaultValue("20/1h") Limit signupPerIp,
        @DefaultValue("3/1h") Limit signupPerEmail,
        @DefaultValue("30/1h") Limit signupConfirmPerIp,
        @DefaultValue("60/1m") Limit invitePerIp,
        /** Busca de escola enquanto digita: várias consultas por pessoa. */
        @DefaultValue("240/1m") Limit inviteSchoolsPerIp
) {

    /**
     * capacity requisições a cada period (janela fixa: o saldo volta inteiro ao fim do período).
     * No YAML: "5/15m" (unidades s, m, h, d) — ver LimitConverter.
     */
    public record Limit(int capacity, Duration period) {

        public Limit {
            if (capacity < 1 || period == null || period.isNegative() || period.isZero()) {
                throw new IllegalArgumentException("Limite inválido: " + capacity + "/" + period);
            }
        }

        public static Limit parse(String text) {
            String[] parts = text == null ? new String[0] : text.trim().split("/");
            if (parts.length != 2 || parts[1].length() < 2) {
                throw new IllegalArgumentException("Limite inválido (use \"5/15m\"): " + text);
            }
            int capacity = Integer.parseInt(parts[0].trim());
            String period = parts[1].trim();
            long amount = Long.parseLong(period.substring(0, period.length() - 1));
            Duration duration = switch (period.charAt(period.length() - 1)) {
                case 's' -> Duration.ofSeconds(amount);
                case 'm' -> Duration.ofMinutes(amount);
                case 'h' -> Duration.ofHours(amount);
                case 'd' -> Duration.ofDays(amount);
                default -> throw new IllegalArgumentException("Unidade inválida (s, m, h, d): " + text);
            };
            return new Limit(capacity, duration);
        }
    }

    public enum ClientIpStrategy {
        /** 1º IP do X-Forwarded-For (a Vercel sobrescreve o header com o IP real do cliente). */
        FIRST_FORWARDED,
        /** Último IP do X-Forwarded-For (ex.: AWS ALB, que acrescenta o IP do cliente no fim). */
        LAST_FORWARDED,
        /** IP da conexão TCP (sem proxy na frente). */
        REMOTE_ADDR
    }
}
