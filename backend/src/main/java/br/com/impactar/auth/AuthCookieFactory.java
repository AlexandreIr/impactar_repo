package br.com.impactar.auth;

import java.time.Duration;
import java.util.Optional;

import br.com.impactar.config.JwtProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Cookies da sessão: impactar_token (JWT, 15 min) e impactar_refresh (7 dias). */
@Component
public class AuthCookieFactory {

    private final JwtProperties properties;

    public AuthCookieFactory(JwtProperties properties) {
        this.properties = properties;
    }

    public ResponseCookie access(String jwt) {
        return cookie(properties.cookieName(), jwt, properties.expiration());
    }

    public ResponseCookie refresh(String rawToken) {
        return cookie(properties.refreshCookieName(), rawToken, properties.refreshExpiration());
    }

    public ResponseCookie clearAccess() {
        return cookie(properties.cookieName(), "", Duration.ZERO);
    }

    public ResponseCookie clearRefresh() {
        return cookie(properties.refreshCookieName(), "", Duration.ZERO);
    }

    public Optional<String> readRefresh(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (properties.refreshCookieName().equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                return Optional.of(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private ResponseCookie cookie(String name, String value, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
