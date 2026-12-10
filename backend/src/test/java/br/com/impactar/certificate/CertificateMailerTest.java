package br.com.impactar.certificate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.notification.EmailCancelledException;
import br.com.impactar.notification.EmailKind;
import br.com.impactar.notification.EmailOutbox;
import br.com.impactar.notification.EmailService;
import br.com.impactar.notification.OutgoingEmail;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CertificateMailerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final byte[] PDF = "%PDF-teste".getBytes();

    private final EmailService emailService = mock(EmailService.class);
    private final CertificateRepository repository = mock(CertificateRepository.class);
    private final CertificatePdfRenderer renderer = mock(CertificatePdfRenderer.class);
    private final CertificateMailer mailer =
            new CertificateMailer(emailService, repository, renderer, "https://impactar.com.br/");

    private static Certificate certificate() {
        Certificate certificate = Certificate.forCourse(UUID.randomUUID(), UUID.randomUUID(), "ABCD-EFGH-JKLM",
                "Maria Souza", "Avaliação Formativa", 20);
        ReflectionTestUtils.setField(certificate, "id", UUID.randomUUID());
        return certificate;
    }

    @Test
    void queueStoresOnlyCertificateReference() {
        Certificate certificate = certificate();

        mailer.queue("ana@sp.gov.br", certificate);

        verify(emailService).enqueueGenerated(EmailKind.CERTIFICATE, "ana@sp.gov.br",
                "Certificado: Avaliação Formativa", certificate.getId());
    }

    @Test
    void buildRendersPdfAttachmentAtSendTime() {
        Certificate certificate = certificate();
        when(repository.findById(certificate.getId())).thenReturn(Optional.of(certificate));
        when(renderer.render(any())).thenReturn(PDF);
        EmailOutbox row = EmailOutbox.generated(EmailKind.CERTIFICATE, "ana@sp.gov.br",
                "Certificado: Avaliação Formativa", certificate.getId(), NOW);

        OutgoingEmail email = mailer.build(row);

        assertEquals("ana@sp.gov.br", email.to());
        assertArrayEquals(PDF, email.attachment().content());
        assertEquals("application/pdf", email.attachment().contentType());
        assertTrue(email.attachment().fileName().endsWith(".pdf"));
        assertTrue(email.html().contains("https://impactar.com.br/validar/ABCD-EFGH-JKLM"));
    }

    @Test
    void missingCertificateCancelsTheEmail() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(EmailCancelledException.class, () -> mailer.build(
                EmailOutbox.generated(EmailKind.CERTIFICATE, "ana@sp.gov.br", "C", id, NOW)));
    }
}
