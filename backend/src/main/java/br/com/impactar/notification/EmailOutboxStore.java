package br.com.impactar.notification;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Operações transacionais curtas da fila. O envio (HTTP/SMTP) acontece fora delas. */
@Component
public class EmailOutboxStore {

    /** Chave do advisory lock da reserva de lote (qualquer número fixo e exclusivo). */
    static final long CLAIM_LOCK_KEY = 0x494D_5041_4354L;   // "IMPACT"
    static final ZoneId QUOTA_ZONE = ZoneId.of("America/Sao_Paulo");

    private static final EnumSet<EmailStatus> FINISHED =
            EnumSet.of(EmailStatus.SENT, EmailStatus.FAILED, EmailStatus.CANCELLED);

    private final EmailOutboxRepository repository;
    private final MailProperties properties;

    public EmailOutboxStore(EmailOutboxRepository repository, MailProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    /**
     * Reserva o próximo lote (status SENDING): primeiro a prioridade 1, depois as demais,
     * respeitando a cota do dia (fuso de São Paulo).
     */
    @Transactional
    public List<EmailOutbox> claimBatch(Instant now) {
        if (!repository.tryClaimLock(CLAIM_LOCK_KEY)) {
            return List.of();
        }

        EmailOutboxRepository.QuotaUsage usage =
                repository.usageSince(startOfDay(now), EmailBand.BULK.minPriority());
        long usedTotal = value(usage == null ? null : usage.getTotal());
        long usedBulk = value(usage == null ? null : usage.getBulk());

        DailyQuota quota = properties.quota();
        List<EmailOutbox> batch = new ArrayList<>();

        for (EmailBand band : EmailBand.values()) {
            int room = properties.batchSize() - batch.size();
            int allowed = Math.min(room, quota.allowance(band, usedTotal, usedBulk));
            if (allowed <= 0) {
                continue;
            }
            List<EmailOutbox> claimed = repository.lockDue(now, band.minPriority(), band.maxPriority(), allowed);
            claimed.forEach(email -> email.claim(now));
            batch.addAll(claimed);

            usedTotal += claimed.size();
            if (band == EmailBand.BULK) {
                usedBulk += claimed.size();
            }
        }
        return batch;
    }

    @Transactional
    public void markSent(UUID id, Instant now) {
        repository.findById(id).ifPresent(email -> email.markSent(now));
    }

    @Transactional
    public void markFailure(UUID id, String error, Instant now) {
        repository.findById(id).ifPresent(email ->
                email.registerFailure(error, now, properties.maxAttempts(), properties.retryBackoff()));
    }

    @Transactional
    public void cancel(UUID id, String reason) {
        repository.findById(id).ifPresent(email -> email.cancel(reason));
    }

    @Transactional
    public int releaseStuck(Instant now) {
        return repository.releaseStuck(now.minus(properties.stuckAfter()));
    }

    @Transactional
    public int purgeFinished(Instant now) {
        return repository.deleteFinishedBefore(FINISHED, now.minus(properties.retention()));
    }

    static Instant startOfDay(Instant now) {
        return now.atZone(QUOTA_ZONE).toLocalDate().atStartOfDay(QUOTA_ZONE).toInstant();
    }

    private static long value(Long number) {
        return number == null ? 0 : number;
    }
}
