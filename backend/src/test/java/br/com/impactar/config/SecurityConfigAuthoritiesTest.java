package br.com.impactar.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/** Primeiro acesso (D5): termo pendente bloqueia antes da troca de senha. */
class SecurityConfigAuthoritiesTest {

    private final JwtAuthenticationConverter converter = new SecurityConfig().jwtAuthenticationConverter();

    private List<String> authorities(boolean tc, boolean mcp) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject("user")
                .claim("role", "STUDENT")
                .claim("tc", tc)
                .claim("mcp", mcp)
                .build();
        // Só os papéis: o Spring Security 7 também adiciona FACTOR_BEARER (fator de autenticação), que não importa aqui.
        return converter.convert(jwt).getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .toList();
    }

    @Test
    void pendingTermsComesFirst() {
        assertEquals(List.of("ROLE_TERMS_ACCEPTANCE_REQUIRED"), authorities(true, true));
        assertEquals(List.of("ROLE_TERMS_ACCEPTANCE_REQUIRED"), authorities(true, false));
    }

    @Test
    void passwordChangeAfterTerms() {
        assertEquals(List.of("ROLE_PASSWORD_CHANGE_REQUIRED"), authorities(false, true));
    }

    @Test
    void regularRoleWhenNothingPending() {
        assertEquals(List.of("ROLE_STUDENT"), authorities(false, false));
    }
}
