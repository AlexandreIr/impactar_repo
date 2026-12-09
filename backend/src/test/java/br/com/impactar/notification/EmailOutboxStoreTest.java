package br.com.impactar.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class EmailOutboxStoreTest {

    /** 12h UTC = 9h em São Paulo. */
    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    private final EmailOutboxRepository repository = mock(EmailOutboxRepository.class);
    private final EmailOutboxStore store = new EmailOutboxStore(repository, properties(20));

    static MailProperties properties(int batchSize) {
        return new MailProperties("impactar", null, null, true, 300, 50, 200, batchSize, 5,
                List.of(Duration.ofMinutes(1)), Duration.ofMinutes(10), Duration.ofDays(90));
    }

    private static EmailOutboxRepository.QuotaUsage usage(long total, long bulk) {
        return new EmailOutboxRepository.QuotaUsage() {
            @Override
            public Long getTotal() {
                return total;
            }

            @Override
            public Long getBulk() {
                return bulk;
            }
        };
    }

    private static List<EmailOutbox> pending(EmailKind kind, int count) {
        List<EmailOutbox> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(kind.generated()
                    ? EmailOutbox.generated(kind, "p" + i + "@sp.gov.br", "S", UUID.randomUUID(), NOW)
                    : EmailOutbox.stored(kind, "p" + i + "@sp.gov.br", "S", "<p/>", "t", NOW));
        }
        return list;
    }

    @Test
    void quotaDayStartsAtMidnightInSaoPaulo() {
        assertEquals(Instant.parse("2026-12-01T03:00:00Z"), EmailOutboxStore.startOfDay(NOW));
        assertEquals(Instant.parse("2026-11-30T03:00:00Z"),
                EmailOutboxStore.startOfDay(Instant.parse("2026-12-01T02:59:00Z")));
    }

    @Test
    void claimsHighPriorityFirstThenFillsBatch() {
        when(repository.tryClaimLock(anyLong())).thenReturn(true);
        when(repository.usageSince(EmailOutboxStore.startOfDay(NOW), 5)).thenReturn(usage(0, 0));
        when(repository.lockDue(NOW, 1, 1, 20)).thenReturn(pending(EmailKind.PASSWORD_RESET, 3));
        when(repository.lockDue(NOW, 2, 4, 17)).thenReturn(pending(EmailKind.CERTIFICATE, 2));
        when(repository.lockDue(NOW, 5, 9, 15)).thenReturn(pending(EmailKind.CREDENTIALS_WELCOME, 15));

        List<EmailOutbox> batch = store.claimBatch(NOW);

        assertEquals(20, batch.size());
        assertEquals(EmailKind.PASSWORD_RESET, batch.getFirst().getKind());
        assertEquals(EmailKind.CREDENTIALS_WELCOME, batch.getLast().getKind());
        assertTrue(batch.stream().allMatch(e -> e.getStatus() == EmailStatus.SENDING));
    }

    @Test
    void bulkCapReachedOnlyResetsAndNormalLeave() {
        when(repository.tryClaimLock(anyLong())).thenReturn(true);
        when(repository.usageSince(EmailOutboxStore.startOfDay(NOW), 5)).thenReturn(usage(200, 200));
        when(repository.lockDue(NOW, 1, 1, 20)).thenReturn(pending(EmailKind.PASSWORD_RESET, 1));
        when(repository.lockDue(NOW, 2, 4, 19)).thenReturn(pending(EmailKind.CERTIFICATE, 1));

        List<EmailOutbox> batch = store.claimBatch(NOW);

        assertEquals(2, batch.size());
        verify(repository, never()).lockDue(eq(NOW), eq(5), eq(9), anyInt());
    }

    @Test
    void generalQuotaExhaustedStillClaimsPasswordReset() {
        when(repository.tryClaimLock(anyLong())).thenReturn(true);
        when(repository.usageSince(EmailOutboxStore.startOfDay(NOW), 5)).thenReturn(usage(250, 200));
        when(repository.lockDue(NOW, 1, 1, 20)).thenReturn(pending(EmailKind.PASSWORD_RESET, 1));

        List<EmailOutbox> batch = store.claimBatch(NOW);

        assertEquals(1, batch.size());
        assertEquals(EmailKind.PASSWORD_RESET, batch.getFirst().getKind());
        verify(repository, never()).lockDue(eq(NOW), eq(2), eq(4), anyInt());
        verify(repository, never()).lockDue(eq(NOW), eq(5), eq(9), anyInt());
    }

    @Test
    void claimsAreCountedAgainstTheQuotaOfLaterBands() {
        // 245 usados: sobram 5 na cota geral; 3 resets claimed consomem 3 deles
        when(repository.tryClaimLock(anyLong())).thenReturn(true);
        when(repository.usageSince(EmailOutboxStore.startOfDay(NOW), 5)).thenReturn(usage(245, 100));
        when(repository.lockDue(NOW, 1, 1, 20)).thenReturn(pending(EmailKind.PASSWORD_RESET, 3));
        when(repository.lockDue(NOW, 2, 4, 2)).thenReturn(pending(EmailKind.CERTIFICATE, 2));

        assertEquals(5, store.claimBatch(NOW).size());
        verify(repository, never()).lockDue(eq(NOW), eq(5), eq(9), anyInt());
    }

    @Test
    void anotherInstanceHoldingTheLockMeansNothingClaimed() {
        when(repository.tryClaimLock(anyLong())).thenReturn(false);

        assertTrue(store.claimBatch(NOW).isEmpty());
        verify(repository, never()).lockDue(eq(NOW), anyInt(), anyInt(), anyInt());
    }
}
