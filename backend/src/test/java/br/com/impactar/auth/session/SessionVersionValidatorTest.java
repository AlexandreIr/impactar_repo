package br.com.impactar.auth.session;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import br.com.impactar.user.UserRepository;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class SessionVersionValidatorTest {

    private final UUID userId = UUID.randomUUID();
    private final UserRepository userRepository = mock(UserRepository.class);
    private final SessionVersionValidator validator = new SessionVersionValidator(userRepository);

    private Jwt jwt(Long version) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "HS256").subject(userId.toString());
        if (version != null) {
            builder.claim("sv", version);
        }
        return builder.build();
    }

    @Test
    void currentVersionIsAccepted() {
        when(userRepository.findActiveSessionVersion(userId)).thenReturn(Optional.of(2L));

        assertFalse(validator.validate(jwt(2L)).hasErrors());
    }

    @Test
    void tokenIssuedBeforeLogoutAllIsRejected() {
        when(userRepository.findActiveSessionVersion(userId)).thenReturn(Optional.of(3L));

        assertTrue(validator.validate(jwt(2L)).hasErrors());
    }

    @Test
    void inactiveOrRemovedUserIsRejected() {
        when(userRepository.findActiveSessionVersion(userId)).thenReturn(Optional.empty());

        assertTrue(validator.validate(jwt(2L)).hasErrors());
    }

    @Test
    void tokenWithoutVersionIsRejected() {
        assertTrue(validator.validate(jwt(null)).hasErrors());
    }
}
