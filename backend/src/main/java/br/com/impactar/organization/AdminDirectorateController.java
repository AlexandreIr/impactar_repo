package br.com.impactar.organization;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/admin/directorates -> todas as diretorias de ensino, por nome.
 * Somente ADMIN (regra /admin/** no SecurityConfig). Usado na atribuição de trilhas.
 */
@RestController
@RequestMapping("/admin/directorates")
public class AdminDirectorateController {

    public record DirectorateResponse(UUID id, String name) {
    }

    private final RegionalDirectorateRepository repository;

    public AdminDirectorateController(RegionalDirectorateRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<DirectorateResponse> list() {
        return repository.findAllByOrderByNameAsc().stream()
                .map(directorate -> new DirectorateResponse(directorate.getId(), directorate.getName()))
                .toList();
    }
}
