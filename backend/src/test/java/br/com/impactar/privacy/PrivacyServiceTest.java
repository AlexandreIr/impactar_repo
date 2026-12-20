package br.com.impactar.privacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.TemporaryPasswordGenerator;
import br.com.impactar.auth.session.RefreshTokenService;
import br.com.impactar.shared.ApiException;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

class PrivacyServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T20:00:00Z");

    private final PrivacyStore store = mock(PrivacyStore.class);
    private final RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AuditLog auditLog = mock(AuditLog.class);
    private final PrivacyService service = new PrivacyService(store, refreshTokenService, passwordEncoder,
            mock(TemporaryPasswordGenerator.class), auditLog, Clock.fixed(NOW, ZoneOffset.UTC));

    private final UUID ana = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private final UUID requestId = UUID.randomUUID();

    @Test
    void completingAnonymizesAfterEndingTheSessionsAndRecordsTheAudit() {
        when(store.lockPending(requestId)).thenReturn(Optional.of(ana));
        when(store.email(ana)).thenReturn("ana@escola.sp.gov.br");
        when(passwordEncoder.encode(any())).thenReturn("hash");

        service.complete(requestId, admin);

        InOrder order = inOrder(refreshTokenService, store, auditLog);
        order.verify(refreshTokenService).revokeAll(ana);
        order.verify(store).anonymize(ana, "ana@escola.sp.gov.br", "removido-" + ana + "@invalid", "hash", NOW);
        order.verify(store).markCompleted(requestId, admin, NOW);
        order.verify(auditLog).recordUser(AuditAction.USER_ANONYMIZED, ana, "A pedido do titular");
    }

    @Test
    void adminCannotCompleteTheOwnRequestNorAResolvedOne() {
        when(store.lockPending(requestId)).thenReturn(Optional.of(admin));
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ApiException.class, () -> service.complete(requestId, admin)).getStatus());

        when(store.lockPending(requestId)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ApiException.class, () -> service.complete(requestId, admin)).getStatus());

        verify(store, never()).anonymize(any(), anyString(), anyString(), anyString(), any());
        verifyNoInteractions(refreshTokenService, auditLog);
    }

    @Test
    void cancellingWithoutAnOpenRequestIsNotFound() {
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.cancel(ana)).getStatus());
    }

    @Test
    void exportWritesDatesAsIsoText() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("emitido_em", Timestamp.from(Instant.parse("2026-12-01T12:00:00Z")));
        row.put("prazo", Date.valueOf(LocalDate.of(2027, 2, 28)));
        row.put("nota", 80);
        row.put("lido_em", null);

        assertEquals(Map.of("emitido_em", "2026-12-01T12:00:00Z", "prazo", "2027-02-28", "nota", 80, "lido_em", ""),
                PrivacyService.plain(row));
    }
}
