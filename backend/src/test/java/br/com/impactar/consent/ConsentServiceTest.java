package br.com.impactar.consent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.impactar.shared.ApiException;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class ConsentServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");
    private static final UUID USER = UUID.randomUUID();

    private final UserConsentRepository repository = mock(UserConsentRepository.class);

    private ConsentService service(String currentVersion) {
        return new ConsentService(repository, new TermsProperties(currentVersion), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void acceptStoresVersionDateAndUserAgent() {
        service("2026-12").accept(USER, "2026-12", "Firefox");

        ArgumentCaptor<UserConsent> saved = ArgumentCaptor.forClass(UserConsent.class);
        verify(repository).save(saved.capture());
        assertEquals(USER, saved.getValue().getUserId());
        assertEquals("2026-12", saved.getValue().getTermsVersion());
        assertEquals(NOW, saved.getValue().getAcceptedAt());
        assertEquals("Firefox", saved.getValue().getUserAgent());
    }

    @Test
    void acceptOfOutdatedVersionIsConflict() {
        ApiException ex = assertThrows(ApiException.class, () -> service("2027-01").accept(USER, "2026-12", "ua"));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(repository, never()).save(any());
    }

    @Test
    void acceptWithoutVersionIsConflict() {
        assertThrows(ApiException.class, () -> service("2026-12").accept(USER, null, "ua"));
        verify(repository, never()).save(any());
    }

    @Test
    void repeatedAcceptIsIgnored() {
        when(repository.existsByUserIdAndTermsVersion(USER, "2026-12")).thenReturn(true);

        service("2026-12").accept(USER, "2026-12", "ua");

        verify(repository, never()).save(any());
    }

    @Test
    void newVersionRequiresNewAcceptance() {
        when(repository.existsByUserIdAndTermsVersion(USER, "2026-12")).thenReturn(true);

        assertTrue(service("2026-12").hasAcceptedCurrent(USER));
        assertFalse(service("2027-01").hasAcceptedCurrent(USER));
    }

    @Test
    void longUserAgentIsTruncated() {
        service("2026-12").accept(USER, "2026-12", "a".repeat(600));

        ArgumentCaptor<UserConsent> saved = ArgumentCaptor.forClass(UserConsent.class);
        verify(repository).save(saved.capture());
        assertEquals(UserConsent.MAX_USER_AGENT, saved.getValue().getUserAgent().length());
    }
}
