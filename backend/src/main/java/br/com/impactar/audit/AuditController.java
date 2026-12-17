package br.com.impactar.audit;

import java.time.LocalDate;

import br.com.impactar.audit.dto.AuditEntryResponse;
import br.com.impactar.shared.PageResponse;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Somente ADMIN (regra /admin/** no SecurityConfig). Só leitura: não há rota para alterar ou apagar.
 *
 * GET /api/admin/audit?category=&search=&from=AAAA-MM-DD&to=AAAA-MM-DD&page=
 */
@RestController
@RequestMapping("/admin/audit")
public class AuditController {

    private final AuditService service;

    public AuditController(AuditService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<AuditEntryResponse> list(
            @RequestParam(name = "category", required = false) AuditCategory category,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.list(category, search, from, to, page);
    }
}
