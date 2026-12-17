package br.com.impactar.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import br.com.impactar.config.JwtProperties;
import br.com.impactar.consent.ConsentService;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final SecretKey KEY =
            new SecretKeySpec("x".repeat(32).getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    private static final JwtProperties PROPERTIES = new JwtProperties("x".repeat(32), Duration.ofMinutes(15),
            "impactar_token", false, Duration.ofDays(7), "impactar_refresh", Duration.ofSeconds(10));

    private final ConsentService consentService = mock(ConsentService.class);
    private final JwtService jwtService =
            new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(KEY)), PROPERTIES, consentService);
    private final JwtDecoder decoder = NimbusJwtDecoder.withSecretKey(KEY).macAlgorithm(MacAlgorithm.HS256).build();

    private User user;

    @BeforeEach
    void setUp() {
        user = new User("Ana", "ana@sp.gov.br", "hash", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
    }

    @Test
    void pendingTermsSetsTcClaim() {
        when(consentService.hasAcceptedCurrent(user.getId())).thenReturn(false);

        Jwt jwt = decoder.decode(jwtService.issue(user));

        assertTrue(jwt.getClaimAsBoolean("tc"));
        assertTrue(jwt.getClaimAsBoolean("mcp"));
        assertEquals(user.getId().toString(), jwt.getSubject());
    }

    @Test
    void sessionVersionGoesInSvClaim() {
        ReflectionTestUtils.setField(user, "sessionVersion", 3L);

        assertEquals(3L, decoder.decode(jwtService.issue(user)).<Number>getClaim("sv").longValue());
        assertEquals(2L, decoder.decode(jwtService.issue(user, 2L)).<Number>getClaim("sv").longValue());
    }

    @Test
    void acceptedTermsClearsTcClaim() {
        when(consentService.hasAcceptedCurrent(user.getId())).thenReturn(true);

        Jwt jwt = decoder.decode(jwtService.issue(user));

        assertFalse(jwt.getClaimAsBoolean("tc"));
    }
}
