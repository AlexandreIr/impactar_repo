package br.com.impactar.report;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.report.dto.DashboardResponse;
import br.com.impactar.shared.ApiException;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * Somente ADMIN (regra /admin/**). Os dois aceitam os mesmos filtros opcionais.
 *
 * GET /api/admin/dashboard?directorateId=&schoolId=&trailId=&certificateDays=
 * GET /api/admin/reports/progress.csv?directorateId=&schoolId=&trailId=
 */
@RestController
@RequestMapping("/admin")
public class ReportController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    private static final int MAX_DAYS = 3650;

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(
            @RequestParam(name = "directorateId", required = false) UUID directorateId,
            @RequestParam(name = "schoolId", required = false) UUID schoolId,
            @RequestParam(name = "trailId", required = false) UUID trailId,
            @RequestParam(name = "certificateDays", required = false) Integer certificateDays) {
        if (certificateDays != null && (certificateDays < 1 || certificateDays > MAX_DAYS)) {
            throw ApiException.badRequest("Período inválido.");
        }
        return service.dashboard(new ReportFilter(directorateId, schoolId, trailId), certificateDays);
    }

    @GetMapping("/reports/progress.csv")
    public ResponseEntity<StreamingResponseBody> progress(
            @RequestParam(name = "directorateId", required = false) UUID directorateId,
            @RequestParam(name = "schoolId", required = false) UUID schoolId,
            @RequestParam(name = "trailId", required = false) UUID trailId,
            CurrentUser admin) {
        ReportFilter filter = new ReportFilter(directorateId, schoolId, trailId);
        service.recordExport(filter);
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(service.fileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(output -> service.writeProgressCsv(filter, admin.id(), output));
    }
}
