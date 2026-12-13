package br.com.impactar.ratelimit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import br.com.impactar.ratelimit.RateLimitProperties.Limit;

import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private static final Limit LOGIN_PER_EMAIL = Limit.parse("5/15m");

    private final FakeTimeMeter clock = new FakeTimeMeter();
    private final RateLimiter limiter = new RateLimiter(true, clock);

    private void attempts(String email, int count) {
        for (int i = 0; i < count; i++) {
            limiter.consume("login-email", email, LOGIN_PER_EMAIL);
        }
    }

    @Test
    void sixthLoginForSameEmailWithinFifteenMinutesIsBlocked() {
        attempts("ana@sp.gov.br", 5);
        clock.advance(Duration.ofMinutes(10));

        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class,
                () -> limiter.consume("login-email", "ana@sp.gov.br", LOGIN_PER_EMAIL));

        assertEquals(300, ex.getRetryAfterSeconds(), "faltam 5 min para a janela de 15 min fechar");
        assertTrue(ex.getMessage().contains("5 minutos"));
    }

    @Test
    void windowRefillsCompletelyAfterPeriod() {
        attempts("ana@sp.gov.br", 5);
        clock.advance(Duration.ofMinutes(15));

        assertDoesNotThrow(() -> attempts("ana@sp.gov.br", 5));
    }

    @Test
    void resetClearsAttempts() {
        attempts("ana@sp.gov.br", 5);

        limiter.reset("login-email", "ana@sp.gov.br");

        assertDoesNotThrow(() -> attempts("ana@sp.gov.br", 5));
    }

    @Test
    void keysAndRulesAreIndependent() {
        attempts("ana@sp.gov.br", 5);

        assertDoesNotThrow(() -> attempts("joao@sp.gov.br", 5));
        assertDoesNotThrow(() -> limiter.consume("forgot-email", "ana@sp.gov.br", Limit.parse("3/1h")));
    }

    @Test
    void disabledLimiterNeverBlocks() {
        RateLimiter disabled = new RateLimiter(false, clock);

        assertDoesNotThrow(() -> {
            for (int i = 0; i < 100; i++) {
                disabled.consume("login-email", "ana@sp.gov.br", LOGIN_PER_EMAIL);
            }
        });
    }

    @Test
    void limitParsesUnits() {
        assertEquals(new Limit(60, Duration.ofMinutes(1)), Limit.parse("60/1m"));
        assertEquals(new Limit(3, Duration.ofHours(1)), Limit.parse(" 3 / 1h "));
        assertEquals(new Limit(10, Duration.ofSeconds(30)), Limit.parse("10/30s"));
        assertEquals(new Limit(1, Duration.ofDays(1)), Limit.parse("1/1d"));
        assertThrows(IllegalArgumentException.class, () -> Limit.parse("5"));
        assertThrows(IllegalArgumentException.class, () -> Limit.parse("5/15x"));
        assertThrows(IllegalArgumentException.class, () -> Limit.parse("0/1m"));
    }
}
