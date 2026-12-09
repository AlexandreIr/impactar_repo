package br.com.impactar.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class EmailServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    private final EmailOutboxRepository repository = mock(EmailOutboxRepository.class);
    private final EmailService service = new EmailService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void enqueueOnlyWritesToTheOutbox() {
        when(repository.save(any(EmailOutbox.class))).thenAnswer(inv -> inv.getArgument(0));

        service.enqueue(EmailKind.PASSWORD_RESET, "ana@sp.gov.br", "Redefinição", "<p>link</p>", "link");

        ArgumentCaptor<EmailOutbox> saved = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(repository).save(saved.capture());
        assertEquals(EmailStatus.PENDING, saved.getValue().getStatus());
        assertEquals(1, saved.getValue().getPriority());
        assertEquals(NOW, saved.getValue().getScheduledAt());
    }

    @Test
    void enqueueGeneratedKeepsOnlyTheReference() {
        UUID certificateId = UUID.randomUUID();
        when(repository.save(any(EmailOutbox.class))).thenAnswer(inv -> inv.getArgument(0));

        service.enqueueGenerated(EmailKind.CERTIFICATE, "ana@sp.gov.br", "Certificado", certificateId);

        ArgumentCaptor<EmailOutbox> saved = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(repository).save(saved.capture());
        assertEquals(certificateId, saved.getValue().getRefId());
        assertNull(saved.getValue().getHtmlBody());
        assertEquals(2, saved.getValue().getPriority());
    }
}
