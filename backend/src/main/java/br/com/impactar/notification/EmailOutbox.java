package br.com.impactar.notification;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** Uma linha da fila de e-mails. Regras de estado ficam aqui (testáveis sem banco). */
@Entity
@Table(name = "email_outbox")
public class EmailOutbox {

    static final int MAX_ERROR_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private EmailKind kind;

    @Column(name = "ref_id", updatable = false)
    private UUID refId;

    @Column(name = "to_email", nullable = false, length = 255, updatable = false)
    private String toEmail;

    @Column(nullable = false, length = 255, updatable = false)
    private String subject;

    @Column(name = "html_body", columnDefinition = "text")
    private String htmlBody;

    @Column(name = "text_body", columnDefinition = "text")
    private String textBody;

    @Column(nullable = false, updatable = false)
    private short priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EmailStatus status = EmailStatus.PENDING;

    @Column(nullable = false)
    private short attempts;

    @Column(name = "last_error", length = MAX_ERROR_LENGTH)
    private String lastError;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EmailOutbox() {
        // JPA
    }

    private EmailOutbox(EmailKind kind, UUID refId, String toEmail, String subject,
                        String htmlBody, String textBody, Instant now) {
        this.kind = kind;
        this.refId = refId;
        this.toEmail = toEmail;
        this.subject = subject;
        this.htmlBody = htmlBody;
        this.textBody = textBody;
        this.priority = (short) kind.priority();
        this.scheduledAt = now;
        this.createdAt = now;
    }

    /** E-mail com corpo pronto (ex.: link de redefinição de senha). */
    public static EmailOutbox stored(EmailKind kind, String to, String subject, String html, String text, Instant now) {
        if (kind.generated()) {
            throw new IllegalArgumentException(kind + " é gerado no envio: use generated(...)");
        }
        return new EmailOutbox(kind, null, to, subject, html, text, now);
    }

    /** E-mail montado na hora do envio a partir de refId (certificado, usuário...). */
    public static EmailOutbox generated(EmailKind kind, String to, String subject, UUID refId, Instant now) {
        if (!kind.generated() || refId == null) {
            throw new IllegalArgumentException(kind + " precisa de refId e de um EmailContentProvider");
        }
        return new EmailOutbox(kind, refId, to, subject, null, null, now);
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (scheduledAt == null) {
            scheduledAt = createdAt;
        }
    }

    /** Reservado por uma instância do job para envio. */
    public void claim(Instant now) {
        requireStatus(EmailStatus.PENDING);
        this.status = EmailStatus.SENDING;
        this.claimedAt = now;
    }

    /** LGPD: o corpo (link de reset) não fica guardado após o envio. */
    public void markSent(Instant now) {
        this.status = EmailStatus.SENT;
        this.sentAt = now;
        this.claimedAt = null;
        this.lastError = null;
        clearBody();
    }

    /**
     * Falha no envio. backoff[i] é a espera após a (i+1)-ª falha; atingido maxAttempts, vira FAILED.
     */
    public void registerFailure(String error, Instant now, int maxAttempts, List<Duration> backoff) {
        this.attempts++;
        this.lastError = truncate(error);
        this.claimedAt = null;

        if (attempts >= maxAttempts) {
            this.status = EmailStatus.FAILED;
            clearBody();
            return;
        }
        Duration wait = backoff.isEmpty()
                ? Duration.ofMinutes(1)
                : backoff.get(Math.min(attempts - 1, backoff.size() - 1));
        this.status = EmailStatus.PENDING;
        this.scheduledAt = now.plus(wait);
    }

    public void cancel(String reason) {
        this.status = EmailStatus.CANCELLED;
        this.lastError = truncate(reason);
        this.claimedAt = null;
        clearBody();
    }

    private void clearBody() {
        this.htmlBody = null;
        this.textBody = null;
    }

    private void requireStatus(EmailStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("E-mail " + id + " está " + status + ", esperado " + expected);
        }
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= MAX_ERROR_LENGTH ? value : value.substring(0, MAX_ERROR_LENGTH);
    }

    public UUID getId() {
        return id;
    }

    public EmailKind getKind() {
        return kind;
    }

    public UUID getRefId() {
        return refId;
    }

    public String getToEmail() {
        return toEmail;
    }

    public String getSubject() {
        return subject;
    }

    public String getHtmlBody() {
        return htmlBody;
    }

    public String getTextBody() {
        return textBody;
    }

    public int getPriority() {
        return priority;
    }

    public EmailStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public Instant getClaimedAt() {
        return claimedAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
