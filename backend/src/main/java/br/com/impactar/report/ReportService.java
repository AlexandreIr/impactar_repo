package br.com.impactar.report;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.importing.CsvWriter;
import br.com.impactar.report.dto.DashboardResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Painel do admin e exportação de progresso (S3-02). */
@Service
public class ReportService {

    static final List<String> COLUMNS = List.of("nome", "email", "id_funcional", "diretoria", "escola", "trilha",
            "obrigatoria", "prazo", "progresso_percentual", "situacao", "concluida_em", "ultimo_acesso");

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final Duration LOGIN_WINDOW = Duration.ofDays(30);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ReportStore store;
    private final Clock clock;
    private final AuditLog auditLog;

    public ReportService(ReportStore store, Clock clock,
                         AuditLog auditLog) {
        this.store = store;
        this.clock = clock;
        this.auditLog = auditLog;
    }

    /** @param certificateDays período dos certificados em dias; null = desde o início */
    @Transactional(readOnly = true)
    public DashboardResponse dashboard(ReportFilter filter, Integer certificateDays) {
        Instant now = clock.instant();
        return new DashboardResponse(
                store.users(filter, now.minus(LOGIN_WINDOW)),
                store.trails(filter, today()),
                store.certificates(filter, certificateDays == null ? null : now.minus(Duration.ofDays(certificateDays))));
    }

    /** Registra a exportação antes de começar o download: o envio roda fora desta transação. */
    @Transactional
    public void recordExport(ReportFilter filter) {
        List<String> filters = new ArrayList<>();
        if (filter.directorateId() != null) {
            filters.add("diretoria");
        }
        if (filter.schoolId() != null) {
            filters.add("escola");
        }
        if (filter.trailId() != null) {
            filters.add("trilha");
        }
        auditLog.record(AuditAction.PROGRESS_EXPORTED, null, null,
                filters.isEmpty() ? "Todos os alunos" : "Filtrado por: " + String.join(", ", filters));
    }

    /** Grava o CSV direto na resposta. Log só com a contagem e o id do admin (LGPD). */
    @Transactional(readOnly = true)
    public void writeProgressCsv(ReportFilter filter, UUID adminId, OutputStream output) throws IOException {
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
        CsvWriter csv = new CsvWriter(writer, COLUMNS);
        AtomicInteger rows = new AtomicInteger();
        store.forEachProgress(filter, today(), row -> {
            try {
                csv.row(toColumns(row));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);   // o navegador cancelou o download
            }
            rows.incrementAndGet();
        });
        writer.flush();
        log.info("Exportação de progresso: {} linha(s), admin {}", rows.get(), adminId);
    }

    public String fileName() {
        return "progresso-" + today() + ".csv";
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZONE);
    }

    static List<String> toColumns(ProgressRow row) {
        return Arrays.asList(
                row.name(),
                row.email(),
                row.functionalId(),
                row.directorateName(),
                row.schoolName(),
                row.trailTitle(),
                row.mandatory() ? "Sim" : "Não",
                row.dueDate() == null ? null : row.dueDate().format(DATE),
                Integer.toString(row.percent()),
                row.situation().label(),
                row.completedAt() == null ? null : DATE.format(row.completedAt().atZone(ZONE)),
                row.lastLoginAt() == null ? null : DATE_TIME.format(row.lastLoginAt().atZone(ZONE)));
    }
}
