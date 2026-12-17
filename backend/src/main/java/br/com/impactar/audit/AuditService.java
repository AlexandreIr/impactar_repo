package br.com.impactar.audit;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import br.com.impactar.audit.dto.AuditEntryResponse;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.PageResponse;
import br.com.impactar.shared.Text;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta do log de auditoria (só admin) e descarte dos registros com mais de 12 meses. */
@Service
public class AuditService {

    static final int PAGE_SIZE = 30;
    static final int RETENTION_MONTHS = 12;

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private final AuditStore store;
    private final Clock clock;

    public AuditService(AuditStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    /** from e to são dias em São Paulo, os dois inclusive. */
    @Transactional(readOnly = true)
    public PageResponse<AuditEntryResponse> list(AuditCategory category, String search, LocalDate from, LocalDate to,
                                                 int page) {
        if (from != null && to != null && to.isBefore(from)) {
            throw ApiException.badRequest("A data final não pode ser anterior à inicial.");
        }
        AuditFilter filter = new AuditFilter(category, Text.trimToNull(search),
                from == null ? null : startOf(from),
                to == null ? null : startOf(to.plusDays(1)));
        int number = Math.max(page, 0);

        long total = store.count(filter);
        List<AuditEntryResponse> content = total == 0
                ? List.of()
                : store.list(filter, PAGE_SIZE, (long) number * PAGE_SIZE);
        return new PageResponse<>(content, number, PAGE_SIZE, total, (int) ((total + PAGE_SIZE - 1) / PAGE_SIZE));
    }

    /** Todo dia, 4h15 em São Paulo. */
    @Scheduled(cron = "${app.audit.purge-cron:0 15 4 * * *}", zone = "America/Sao_Paulo")
    @Transactional
    public void purgeExpired() {
        int deleted = store.deleteBefore(clock.instant().atZone(ZONE).minusMonths(RETENTION_MONTHS).toInstant());
        log.info("Auditoria: {} registro(s) com mais de 12 meses removido(s)", deleted);
    }

    private static Instant startOf(LocalDate day) {
        return day.atStartOfDay(ZONE).toInstant();
    }
}
