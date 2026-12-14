package br.com.impactar.organization;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/admin/schools?search= -> até 20 escolas (nome da escola ou da diretoria).
 * Somente ADMIN (regra /admin/** no SecurityConfig). Usado no formulário de usuário.
 */
@RestController
@RequestMapping("/admin/schools")
public class AdminSchoolController {

    private static final int LIMIT = 20;
    private static final int MIN_TERM = 2;

    private final SchoolRepository schoolRepository;

    public AdminSchoolController(SchoolRepository schoolRepository) {
        this.schoolRepository = schoolRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<SchoolRef> search(@RequestParam(name = "search", defaultValue = "") String search) {
        String term = search.trim().toLowerCase(Locale.ROOT);
        if (term.length() < MIN_TERM) {
            return List.of();
        }
        // Curingas do LIKE digitados pelo usuário viram texto comum
        String escaped = term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return schoolRepository.searchRefs(escaped, PageRequest.of(0, LIMIT));
    }
}
