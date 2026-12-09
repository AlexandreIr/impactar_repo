package br.com.impactar.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class EmailOutboxTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final List<Duration> BACKOFF =
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15), Duration.ofMinutes(60));

    private static EmailOutbox reset() {
        return EmailOutbox.stored(EmailKind.PASSWORD_RESET, "ana@sp.gov.br", "Redefinição",
                "<a href='https://x/redefinir-senha?token=abc'>", "token=abc", NOW);
    }

    @Test
    void priorityComesFromKind() {
        assertEquals(1, reset().getPriority());
        assertEquals(2, EmailOutbox.generated(EmailKind.CERTIFICATE, "a@b.com", "C", UUID.randomUUID(), NOW).getPriority());
        assertEquals(5, EmailOutbox.generated(EmailKind.CREDENTIALS_WELCOME, "a@b.com", "W", UUID.randomUUID(), NOW).getPriority());
    }

    @Test
    void generatedKindsNeverStoreBody() {
        EmailOutbox welcome = EmailOutbox.generated(EmailKind.CREDENTIALS_WELCOME, "a@b.com", "W", UUID.randomUUID(), NOW);

        assertNull(welcome.getHtmlBody());
        assertNull(welcome.getTextBody());
        assertThrows(IllegalArgumentException.class,
                () -> EmailOutbox.stored(EmailKind.CREDENTIALS_WELCOME, "a@b.com", "W", "senha", "senha", NOW));
        assertThrows(IllegalArgumentException.class,
                () -> EmailOutbox.generated(EmailKind.CERTIFICATE, "a@b.com", "C", null, NOW));
    }

    @Test
    void sentClearsBody() {
        EmailOutbox email = reset();
        email.claim(NOW);

        email.markSent(NOW.plusSeconds(2));

        assertEquals(EmailStatus.SENT, email.getStatus());
        assertEquals(NOW.plusSeconds(2), email.getSentAt());
        assertNull(email.getHtmlBody());
        assertNull(email.getTextBody());
        assertNull(email.getClaimedAt());
    }

    @Test
    void failuresFollowBackoffAndFailAfterMaxAttempts() {
        EmailOutbox email = reset();
        Instant at = NOW;

        for (int attempt = 1; attempt <= 4; attempt++) {
            email.claim(at);
            email.registerFailure("Brevo respondeu 503", at, 5, BACKOFF);

            assertEquals(EmailStatus.PENDING, email.getStatus());
            assertEquals(attempt, email.getAttempts());
            assertEquals(at.plus(BACKOFF.get(attempt - 1)), email.getScheduledAt());
            assertNotNull(email.getHtmlBody(), "corpo mantido enquanto há novas tentativas");
            at = email.getScheduledAt();
        }

        email.claim(at);
        email.registerFailure("Brevo respondeu 503", at, 5, BACKOFF);

        assertEquals(EmailStatus.FAILED, email.getStatus());
        assertEquals(5, email.getAttempts());
        assertEquals("Brevo respondeu 503", email.getLastError());
        assertNull(email.getHtmlBody());
        assertNull(email.getTextBody());
    }

    @Test
    void lastErrorIsTruncated() {
        EmailOutbox email = reset();
        email.claim(NOW);

        email.registerFailure("x".repeat(2000), NOW, 5, BACKOFF);

        assertEquals(EmailOutbox.MAX_ERROR_LENGTH, email.getLastError().length());
    }

    @Test
    void cancelClearsBody() {
        EmailOutbox email = reset();

        email.cancel("Substituído");

        assertEquals(EmailStatus.CANCELLED, email.getStatus());
        assertNull(email.getHtmlBody());
    }

    @Test
    void cannotClaimTwice() {
        EmailOutbox email = reset();
        email.claim(NOW);

        assertThrows(IllegalStateException.class, () -> email.claim(NOW));
    }
}
