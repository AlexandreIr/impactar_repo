package br.com.impactar.notification;

import java.time.Clock;
import java.util.Collection;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Porta de entrada para e-mails: só enfileira em email_outbox.
 * Participa da transação de quem chama: o e-mail só entra na fila se a operação for confirmada.
 * O envio é feito pelo {@link EmailOutboxProcessor}.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final EmailOutboxRepository repository;
    private final Clock clock;

    public EmailService(EmailOutboxRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** E-mail com corpo pronto. */
    @Transactional
    public UUID enqueue(EmailKind kind, String to, String subject, String html, String text) {
        return save(EmailOutbox.stored(kind, to, subject, html, text, clock.instant()));
    }

    /** E-mail montado no envio por um EmailContentProvider a partir de refId. */
    @Transactional
    public UUID enqueueGenerated(EmailKind kind, String to, String subject, UUID refId) {
        return save(EmailOutbox.generated(kind, to, subject, refId, clock.instant()));
    }

    /** Cancela e-mails ainda pendentes desses tipos para refId. */
    @Transactional
    public int cancelPending(UUID refId, Collection<EmailKind> kinds, String reason) {
        return repository.cancelPending(refId, kinds, reason);
    }

    private UUID save(EmailOutbox email) {
        UUID id = repository.save(email).getId();
        log.info("E-mail {} enfileirado (id={}, prioridade={})", email.getKind(), id, email.getPriority());
        return id;
    }
}
