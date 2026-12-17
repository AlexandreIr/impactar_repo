package br.com.impactar.auth.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.config.JwtProperties;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class RefreshTokenServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-10T12:00:00Z");
    private static final JwtProperties PROPERTIES = new JwtProperties("x".repeat(32), Duration.ofMinutes(15),
            "impactar_token", false, Duration.ofDays(7), "impactar_refresh", Duration.ofSeconds(10));

    private final RefreshTokenRepository repository = mock(RefreshTokenRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);

    /** "Banco" em memória, indexado pelo hash. */
    private final Map<String, RefreshToken> byHash = new HashMap<>();
    private User user;

    @BeforeEach
    void setUp() {
        user = new User("Ana", "ana@sp.gov.br", "hash", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        when(userRepository.findForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.findActiveSessionVersion(user.getId())).thenReturn(Optional.of(1L));

        when(repository.save(any(RefreshToken.class))).thenAnswer(inv -> {
            RefreshToken token = inv.getArgument(0);
            ReflectionTestUtils.setField(token, "id", UUID.randomUUID());
            byHash.put(token.getTokenHash(), token);
            return token;
        });
        when(repository.findForUpdate(anyString())).thenAnswer(inv -> Optional.ofNullable(byHash.get(inv.getArgument(0))));
        when(repository.findUserIdByTokenHash(anyString())).thenAnswer(inv ->
                Optional.ofNullable(byHash.get(inv.getArgument(0))).map(RefreshToken::getUserId));
        when(repository.findByTokenHash(anyString())).thenAnswer(inv -> Optional.ofNullable(byHash.get(inv.getArgument(0))));
        when(repository.findById(any(UUID.class))).thenAnswer(inv -> byHash.values().stream()
                .filter(token -> inv.getArgument(0).equals(token.getId()))
                .findFirst());
    }

    private RefreshTokenService at(Instant now) {
        return new RefreshTokenService(repository, userRepository, PROPERTIES, Clock.fixed(now, ZoneOffset.UTC),
                events);
    }

    private RefreshToken stored(String raw) {
        return byHash.get(ResetTokens.hash(raw));
    }

    @Test
    void issueStoresOnlyHashWithSevenDayExpiry() {
        String raw = at(T0).issue(user.getId(), "Firefox");

        RefreshToken token = stored(raw);
        assertNotEquals(raw, token.getTokenHash());
        assertEquals(64, token.getTokenHash().length());
        assertEquals(T0.plus(Duration.ofDays(7)), token.getExpiresAt());
        assertEquals("Firefox", token.getUserAgent());
    }

    @Test
    void rotateRevokesOldAndReturnsNewToken() {
        String first = at(T0).issue(user.getId(), "ua");

        RefreshTokenService.Rotation rotation = at(T0.plusSeconds(60)).rotate(first, "ua");

        assertSame(user, rotation.user());
        assertNotEquals(first, rotation.refreshToken());
        RefreshToken old = stored(first);
        assertEquals(T0.plusSeconds(60), old.getRevokedAt());
        assertEquals(stored(rotation.refreshToken()).getId(), old.getReplacedBy());
        assertNull(stored(rotation.refreshToken()).getRevokedAt());
    }

    @Test
    void expiredTokenIsRejected() {
        String raw = at(T0).issue(user.getId(), "ua");

        ApiException ex = assertThrows(ApiException.class,
                () -> at(T0.plus(Duration.ofDays(7))).rotate(raw, "ua"));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    void unknownOrMissingTokenIsRejected() {
        assertThrows(ApiException.class, () -> at(T0).rotate("nao-existe", "ua"));
        assertThrows(ApiException.class, () -> at(T0).rotate(null, "ua"));
        assertThrows(ApiException.class, () -> at(T0).rotate("  ", "ua"));
    }

    @Test
    void reuseWithinGraceIsAcceptedWithoutRevokingEverything() {
        String first = at(T0).issue(user.getId(), "ua");
        at(T0).rotate(first, "ua");                       // aba 1

        RefreshTokenService.Rotation tab2 = at(T0.plusSeconds(5)).rotate(first, "ua");   // aba 2, mesmo cookie

        assertSame(user, tab2.user());
        verify(repository, never()).revokeAllActive(any(), any());
    }

    @Test
    void reuseWithinGraceAfterChainedRotationIsAccepted() {
        String first = at(T0).issue(user.getId(), "ua");
        String second = at(T0).rotate(first, "ua").refreshToken();     // aba 1
        at(T0.plusSeconds(3)).rotate(second, "ua");                     // aba 1 renova de novo

        RefreshTokenService.Rotation tab2 = at(T0.plusSeconds(5)).rotate(first, "ua");   // aba 2, cookie antigo

        assertSame(user, tab2.user());
        verify(repository, never()).revokeAllActive(any(), any());
    }

    @Test
    void reuseWithinGraceAfterSessionEndedIsRejected() {
        String first = at(T0).issue(user.getId(), "ua");
        String second = at(T0).rotate(first, "ua").refreshToken();
        stored(second).revoke(T0.plusSeconds(2));                       // reset de senha / revokeAll

        ApiException ex = assertThrows(ApiException.class, () -> at(T0.plusSeconds(5)).rotate(first, "ua"));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(repository, never()).revokeAllActive(any(), any());       // não derruba um login novo
        verify(repository, times(2)).save(any(RefreshToken.class));      // issue + 1ª rotação; nenhuma sessão nova
    }

    @Test
    void reuseAfterGraceRevokesAllSessions() {
        String first = at(T0).issue(user.getId(), "ua");
        at(T0).rotate(first, "ua");

        ApiException ex = assertThrows(ApiException.class, () -> at(T0.plusSeconds(11)).rotate(first, "ua"));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(repository).revokeAllActive(user.getId(), T0.plusSeconds(11));
        verify(userRepository).incrementSessionVersion(user.getId());
        verify(events).publishEvent(new SessionsRevokedEvent(user.getId()));
    }

    @Test
    void loggedOutTokenIsRejectedWithoutDroppingNewLogin() {
        String raw = at(T0).issue(user.getId(), "ua");
        at(T0).revoke(raw);

        assertThrows(ApiException.class, () -> at(T0.plusSeconds(1)).rotate(raw, "ua"));
        verify(repository, never()).revokeAllActive(any(), any());
        verify(userRepository, never()).incrementSessionVersion(any());
    }

    @Test
    void revokeAllInvalidatesAccessTokensBeforeRefreshTokens() {
        at(T0).revokeAll(user.getId());

        InOrder order = inOrder(userRepository, repository);
        order.verify(userRepository).incrementSessionVersion(user.getId());   // trava o usuário primeiro
        order.verify(repository).revokeAllActive(user.getId(), T0);
        verify(events).publishEvent(new SessionsRevokedEvent(user.getId()));
    }

    @Test
    void rotateLocksUserBeforeToken() {
        String raw = at(T0).issue(user.getId(), "ua");

        at(T0.plusSeconds(60)).rotate(raw, "ua");

        InOrder order = inOrder(userRepository, repository);
        order.verify(userRepository).findForUpdate(user.getId());
        order.verify(repository).findForUpdate(anyString());
    }

    @Test
    void deactivatedUserLosesSessionOnNextRefresh() {
        String raw = at(T0).issue(user.getId(), "ua");
        user.setActive(false);

        assertThrows(ApiException.class, () -> at(T0.plusSeconds(60)).rotate(raw, "ua"));
        verify(repository).revokeAllActive(user.getId(), T0.plusSeconds(60));
        assertNull(stored(raw).getRevokedAt(), "não rotaciona para usuário inativo");
    }

    @Test
    void logoutRevokesTokenAndIgnoresUnknown() {
        String raw = at(T0).issue(user.getId(), "ua");

        at(T0.plusSeconds(30)).revoke(raw);
        at(T0).revoke("desconhecido");
        at(T0).revoke(null);

        assertEquals(T0.plusSeconds(30), stored(raw).getRevokedAt());
    }

    @Test
    void revokeAllExceptKeepsCurrentSession() {
        String current = at(T0).issue(user.getId(), "ua");

        assertEquals(1L, at(T0).revokeAllExcept(user.getId(), current));

        verify(userRepository).incrementSessionVersion(user.getId());
        verify(repository).revokeAllActiveExcept(user.getId(), stored(current).getId(), T0);
        verify(repository, never()).revokeAllActive(any(), any());
    }

    @Test
    void longUserAgentIsTruncated() {
        String raw = at(T0).issue(user.getId(), "a".repeat(600));

        assertEquals(RefreshToken.MAX_USER_AGENT, stored(raw).getUserAgent().length());
    }
}
