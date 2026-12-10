package br.com.impactar.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Sessão: JWT de acesso curto (expiration) + refresh token longo (refreshExpiration).
 * Os dois vão em cookies httpOnly, SameSite=Lax, Path=/ (o proxy.ts do Next precisa ver o refresh).
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("15m") Duration expiration,
        @DefaultValue("impactar_token") String cookieName,
        boolean cookieSecure,
        @DefaultValue("7d") Duration refreshExpiration,
        @DefaultValue("impactar_refresh") String refreshCookieName,
        /** Reuso de um refresh recém-rotacionado é aceito por esse tempo (abas/requisições paralelas). */
        @DefaultValue("10s") Duration refreshReuseGrace
) {
}
