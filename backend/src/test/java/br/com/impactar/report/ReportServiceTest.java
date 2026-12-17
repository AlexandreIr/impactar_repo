package br.com.impactar.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import br.com.impactar.audit.AuditLog;
import br.com.impactar.report.dto.DashboardResponse;
import br.com.impactar.report.dto.DashboardResponse.CertificateStats;
import br.com.impactar.report.dto.DashboardResponse.UserStats;

import org.junit.jupiter.api.Test;

class ReportServiceTest {

    /** 16/01/2027 às 01:00 em UTC = 15/01/2027 às 22:00 em São Paulo. */
    private static final Instant NOW = Instant.parse("2027-01-16T01:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 15);
    private static final ReportFilter ALL = new ReportFilter(null, null, null);

    private final ReportStore store = mock(ReportStore.class);
    private final ReportService service = new ReportService(
            store, Clock.fixed(NOW, ZoneOffset.UTC), mock(AuditLog.class));

    @Test
    void dashboardUsesTheSaoPauloDateAndTheChosenPeriod() {
        UserStats users = new UserStats(10, 5, 2, 1);
        CertificateStats certificates = new CertificateStats(3, 1);
        when(store.users(ALL, Instant.parse("2026-12-17T01:00:00Z"))).thenReturn(users);
        when(store.trails(ALL, TODAY)).thenReturn(List.of());
        when(store.certificates(ALL, Instant.parse("2026-10-18T01:00:00Z"))).thenReturn(certificates);

        DashboardResponse response = service.dashboard(ALL, 90);

        assertEquals(new DashboardResponse(users, List.of(), certificates), response);
    }

    @Test
    void certificatesWithoutPeriodCountEverything() {
        service.dashboard(ALL, null);

        verify(store).certificates(ALL, null);
    }

    @Test
    void csvHasTheAgreedHeaderEvenWithoutRows() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        service.writeProgressCsv(ALL, UUID.randomUUID(), output);

        assertEquals("\uFEFFnome;email;id_funcional;diretoria;escola;trilha;obrigatoria;prazo;"
                + "progresso_percentual;situacao;concluida_em;ultimo_acesso\r\n", output.toString(StandardCharsets.UTF_8));
        verify(store).forEachProgress(any(), any(), any());
    }

    @Test
    void columnsAreReadableAndInSaoPauloTime() {
        ProgressRow late = new ProgressRow("Ana", "ana@sp.gov.br", "123", "Norte 1", "EE A", "Trilha X", true,
                LocalDate.of(2027, 1, 10), 40, ProgressSituation.ATRASADA, null, NOW);
        ProgressRow done = new ProgressRow("Bia", "bia@sp.gov.br", null, null, null, "Trilha X", false,
                null, 100, ProgressSituation.CONCLUIDA, NOW, null);

        assertEquals(List.of("Ana", "ana@sp.gov.br", "123", "Norte 1", "EE A", "Trilha X", "Sim", "10/01/2027", "40",
                "Atrasada", "", "15/01/2027 22:00"), blanks(ReportService.toColumns(late)));
        assertEquals(Arrays.asList("Bia", "bia@sp.gov.br", null, null, null, "Trilha X", "Não", null, "100",
                "Concluída", "15/01/2027", null), ReportService.toColumns(done));
    }

    @Test
    void fileNameHasTheDate() {
        assertTrue(service.fileName().endsWith("2027-01-15.csv"));
    }

    private static List<String> blanks(List<String> values) {
        return values.stream().map(value -> value == null ? "" : value).toList();
    }
}
