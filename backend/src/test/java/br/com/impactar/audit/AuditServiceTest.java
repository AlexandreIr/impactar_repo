package br.com.impactar.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import br.com.impactar.audit.dto.AuditEntryResponse;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.PageResponse;

import org.junit.jupiter.api.Test;

class AuditServiceTest {

    private final AuditStore store = mock(AuditStore.class);
    private final AuditService service = new AuditService(
            store, Clock.fixed(Instant.parse("2026-12-17T20:00:00Z"), ZoneOffset.UTC));

    @Test
    void daysAreInSaoPauloAndTheLastOneIsIncluded() {
        AuditFilter filter = new AuditFilter(AuditCategory.USERS, "ana",
                Instant.parse("2026-12-01T03:00:00Z"), Instant.parse("2026-12-18T03:00:00Z"));
        when(store.count(filter)).thenReturn(31L);
        when(store.list(filter, 30, 30L)).thenReturn(List.of());

        PageResponse<AuditEntryResponse> page = service.list(
                AuditCategory.USERS, " ana ", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 17), 1);

        assertEquals(2, page.totalPages());
        verify(store).list(filter, 30, 30L);
    }

    @Test
    void refusesAnInvertedPeriod() {
        assertThrows(ApiException.class, () -> service.list(
                null, null, LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 1), 0));
    }

    @Test
    void purgesAfterTwelveMonths() {
        service.purgeExpired();

        verify(store).deleteBefore(Instant.parse("2025-12-17T20:00:00Z"));
    }
}
