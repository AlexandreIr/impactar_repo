package br.com.impactar.notification;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Job da fila: a cada 30 s reserva um lote e envia. Único lugar que chama o EmailDispatcher.
 *
 * Fluxo de cada e-mail: reserva (tx curta) -> monta conteúdo -> envia (sem tx) -> resultado (tx curta).
 * Entrega "pelo menos uma vez": se a instância cair depois de enviar e antes de marcar SENT,
 * o e-mail volta para a fila após app.mail.stuck-after e pode chegar duplicado.
 */
@Component
public class EmailOutboxProcessor {

    private static final Logger log = LoggerFactory.getLogger(EmailOutboxProcessor.class);

    private final EmailOutboxStore store;
    private final EmailDispatcher dispatcher;
    private final Map<EmailKind, EmailContentProvider> providers = new EnumMap<>(EmailKind.class);
    private final MailProperties properties;
    private final Clock clock;

    public EmailOutboxProcessor(EmailOutboxStore store,
                                EmailDispatcher dispatcher,
                                List<EmailContentProvider> providers,
                                MailProperties properties,
                                Clock clock) {
        this.store = store;
        this.dispatcher = dispatcher;
        this.properties = properties;
        this.clock = clock;
        for (EmailContentProvider provider : providers) {
            for (EmailKind kind : provider.kinds()) {
                if (this.providers.putIfAbsent(kind, provider) != null) {
                    throw new IllegalStateException("Mais de um EmailContentProvider para " + kind);
                }
            }
        }
        for (EmailKind kind : EmailKind.values()) {
            if (kind.generated() && !this.providers.containsKey(kind)) {
                throw new IllegalStateException("Nenhum EmailContentProvider para " + kind);
            }
        }
        if (!properties.enabled()) {
            log.warn("app.mail.enabled=false: e-mails ficam na fila e não são enviados.");
        }
    }

    @Scheduled(initialDelayString = "${app.mail.initial-delay-ms:20000}",
               fixedDelayString = "${app.mail.poll-interval-ms:30000}")
    public void run() {
        if (!properties.enabled()) {
            return;
        }
        try {
            processBatch();
        } catch (RuntimeException ex) {
            // Banco fora do ar etc.: tenta de novo no próximo ciclo
            log.error("Falha no ciclo da fila de e-mails", ex);
        }
    }

    /** Retorna quantos e-mails foram processados neste ciclo. */
    public int processBatch() {
        int released = store.releaseStuck(clock.instant());
        if (released > 0) {
            log.warn("{} e-mail(s) presos em SENDING voltaram para a fila", released);
        }

        List<EmailOutbox> batch = store.claimBatch(clock.instant());
        batch.forEach(this::deliver);
        return batch.size();
    }

    void deliver(EmailOutbox email) {
        try {
            String via = dispatcher.dispatch(content(email));
            store.markSent(email.getId(), clock.instant());
            log.info("E-mail {} {} enviado via {}", email.getKind(), email.getId(), via);
        } catch (EmailCancelledException ex) {
            store.cancel(email.getId(), ex.getMessage());
            log.info("E-mail {} {} cancelado: {}", email.getKind(), email.getId(), ex.getMessage());
        } catch (RuntimeException ex) {
            String error = EmailErrors.describe(ex);
            store.markFailure(email.getId(), error, clock.instant());
            log.warn("E-mail {} {} falhou (tentativa {}): {}",
                    email.getKind(), email.getId(), email.getAttempts() + 1, error);
        }
    }

    private OutgoingEmail content(EmailOutbox email) {
        if (!email.getKind().generated()) {
            return new OutgoingEmail(email.getToEmail(), email.getSubject(),
                    email.getHtmlBody(), email.getTextBody(), null);
        }
        return providers.get(email.getKind()).build(email);
    }

    /** Retenção (LGPD): todo dia 1º, 3h30 em São Paulo. */
    @Scheduled(cron = "${app.mail.purge-cron:0 30 3 1 * *}", zone = "America/Sao_Paulo")
    public void purge() {
        int deleted = store.purgeFinished(clock.instant());
        log.info("Fila de e-mails: {} registro(s) antigo(s) removido(s)", deleted);
    }
}
