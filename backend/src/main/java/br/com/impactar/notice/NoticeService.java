package br.com.impactar.notice;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.notice.dto.NoticeResponse;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.PageResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Central de notificações (S3-06): avisos dentro da plataforma, sem e-mail (D15).
 * Não confundir com o pacote notification, que é a fila de e-mails.
 */
@Service
public class NoticeService {

    static final int PAGE_SIZE = 20;
    static final Duration KEEP_READ = Duration.ofDays(90);

    private static final Logger log = LoggerFactory.getLogger(NoticeService.class);

    private final NoticeRepository repository;
    private final Clock clock;

    public NoticeService(NoticeRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Cria o mesmo aviso para vários usuários (inserts em lote: hibernate.jdbc.batch_size).
     * Entra na transação de quem chama: se a atribuição falhar, nenhum aviso é gravado.
     * Não inclua dados pessoais de terceiros no título nem no texto.
     *
     * @param link caminho interno do front (ex.: /trilhas/{id}) ou null
     * @return quantidade de avisos criados (usuários repetidos recebem um só)
     */
    @Transactional
    public int notifyAll(Collection<UUID> userIds, NoticeKind kind, String title, String body, String link) {
        Instant now = clock.instant();
        List<Notice> notices = new LinkedHashSet<>(userIds).stream()
                .map(userId -> new Notice(userId, kind, title, body, link, now))
                .toList();
        if (notices.isEmpty()) {
            return 0;
        }
        repository.saveAll(notices);
        log.info("Avisos {}: {} criado(s)", kind, notices.size());
        return notices.size();
    }

    @Transactional(readOnly = true)
    public PageResponse<NoticeResponse> list(CurrentUser user, int page) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(repository.findByUserId(user.id(), pageable).map(NoticeResponse::from));
    }

    @Transactional(readOnly = true)
    public long unreadCount(CurrentUser user) {
        return repository.countByUserIdAndReadAtIsNull(user.id());
    }

    /** Idempotente. Aviso de outro usuário responde 404, como se não existisse. */
    @Transactional
    public void markRead(UUID id, CurrentUser user) {
        Notice notice = repository.findByIdAndUserId(id, user.id())
                .orElseThrow(() -> ApiException.notFound("Notificação não encontrada."));
        notice.markRead(clock.instant());
    }

    @Transactional
    public void markAllRead(CurrentUser user) {
        repository.markAllRead(user.id(), clock.instant());
    }

    /** Todo dia, 3h45 em São Paulo: apaga avisos lidos há mais de 90 dias. */
    @Scheduled(cron = "${app.notices.purge-cron:0 45 3 * * *}", zone = "America/Sao_Paulo")
    @Transactional
    public void purgeRead() {
        int deleted = repository.deleteReadBefore(clock.instant().minus(KEEP_READ));
        log.info("Avisos: {} lido(s) antigo(s) removido(s)", deleted);
    }
}
