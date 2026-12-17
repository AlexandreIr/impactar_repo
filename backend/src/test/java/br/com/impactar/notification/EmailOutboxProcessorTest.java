package br.com.impactar.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class EmailOutboxProcessorTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    private final EmailOutboxStore store = mock(EmailOutboxStore.class);
    private final EmailDispatcher dispatcher = mock(EmailDispatcher.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    /** Provider falso para todos os tipos gerados. */
    private final EmailContentProvider provider = new EmailContentProvider() {
        @Override
        public Set<EmailKind> kinds() {
            return Set.of(EmailKind.CERTIFICATE, EmailKind.CREDENTIALS_RESET, EmailKind.CREDENTIALS_WELCOME,
                    EmailKind.SIGNUP_CONFIRMATION);
        }

        @Override
        public OutgoingEmail build(EmailOutbox email) {
            if (email.getSubject().equals("cancelar")) {
                throw new EmailCancelledException("Usuário inativo.");
            }
            return new OutgoingEmail(email.getToEmail(), email.getSubject(), "<p>gerado</p>", "gerado",
                    new OutgoingEmail.Attachment("certificado.pdf", new byte[] {1}, "application/pdf"));
        }
    };

    private EmailOutboxProcessor processor(boolean enabled) {
        MailProperties properties = new MailProperties("impactar", null, null, enabled, 300, 50, 200, 20, 5,
                List.of(Duration.ofMinutes(1)), Duration.ofMinutes(10), Duration.ofDays(90));
        return new EmailOutboxProcessor(store, dispatcher, List.of(provider), properties, clock);
    }

    private static EmailOutbox withId(EmailOutbox email) {
        ReflectionTestUtils.setField(email, "id", UUID.randomUUID());
        return email;
    }

    @Test
    void storedEmailIsSentAndMarkedSent() {
        EmailOutbox reset = withId(EmailOutbox.stored(EmailKind.PASSWORD_RESET, "ana@sp.gov.br", "Redefinição",
                "<p>link</p>", "link", NOW));
        when(store.claimBatch(NOW)).thenReturn(List.of(reset));
        when(dispatcher.dispatch(any())).thenReturn("Brevo API");

        assertEquals(1, processor(true).processBatch());

        ArgumentCaptor<OutgoingEmail> sent = ArgumentCaptor.forClass(OutgoingEmail.class);
        verify(dispatcher).dispatch(sent.capture());
        assertEquals("ana@sp.gov.br", sent.getValue().to());
        assertEquals("<p>link</p>", sent.getValue().html());
        assertNull(sent.getValue().attachment());
        verify(store).markSent(reset.getId(), NOW);
    }

    @Test
    void generatedEmailUsesProviderContentAndAttachment() {
        EmailOutbox certificate = withId(EmailOutbox.generated(EmailKind.CERTIFICATE, "ana@sp.gov.br",
                "Certificado: Curso", UUID.randomUUID(), NOW));
        when(store.claimBatch(NOW)).thenReturn(List.of(certificate));

        processor(true).processBatch();

        ArgumentCaptor<OutgoingEmail> sent = ArgumentCaptor.forClass(OutgoingEmail.class);
        verify(dispatcher).dispatch(sent.capture());
        assertEquals("certificado.pdf", sent.getValue().attachment().fileName());
        verify(store).markSent(certificate.getId(), NOW);
    }

    @Test
    void deliveryFailureIsRecordedWithoutRecipient() {
        EmailOutbox reset = withId(EmailOutbox.stored(EmailKind.PASSWORD_RESET, "ana@sp.gov.br", "R", "<p/>", "t", NOW));
        when(store.claimBatch(NOW)).thenReturn(List.of(reset));
        when(dispatcher.dispatch(any())).thenThrow(new EmailDeliveryException("Todos os provedores falharam",
                new IllegalStateException("Brevo respondeu 400: destinatário ana@sp.gov.br inválido")));

        processor(true).processBatch();

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(store).markFailure(eq(reset.getId()), error.capture(), eq(NOW));
        assertFalse(error.getValue().contains("ana@sp.gov.br"));
        verify(store, never()).markSent(any(), any());
    }

    @Test
    void cancelledByProviderIsNotRetried() {
        EmailOutbox welcome = withId(EmailOutbox.generated(EmailKind.CREDENTIALS_WELCOME, "ana@sp.gov.br",
                "cancelar", UUID.randomUUID(), NOW));
        when(store.claimBatch(NOW)).thenReturn(List.of(welcome));

        processor(true).processBatch();

        verify(store).cancel(welcome.getId(), "Usuário inativo.");
        verify(store, never()).markFailure(any(), anyString(), any());
        verifyNoInteractions(dispatcher);
    }

    @Test
    void disabledMailDoesNotTouchTheQueue() {
        processor(false).run();

        verifyNoInteractions(store, dispatcher);
    }

    @Test
    void everyGeneratedKindNeedsAProvider() {
        MailProperties properties = new MailProperties("impactar", null, null, true, 300, 50, 200, 20, 5,
                List.of(), Duration.ofMinutes(10), Duration.ofDays(90));

        assertThrows(IllegalStateException.class,
                () -> new EmailOutboxProcessor(store, dispatcher, List.of(), properties, clock));
    }
}
