package br.com.impactar.prerequisite;

import java.util.List;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.prerequisite.dto.CourseRef;
import br.com.impactar.prerequisite.dto.PrerequisiteResponse;
import br.com.impactar.prerequisite.dto.PrerequisitesRequest;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ADMIN e INSTRUCTOR (regra /instructor/** no SecurityConfig).
 *
 * GET /api/instructor/prerequisite-options          -> cursos publicados (id e título)
 * GET /api/instructor/courses/{id}/prerequisites
 * PUT /api/instructor/courses/{id}/prerequisites    -> lista completa; ciclo = 409
 */
@RestController
@RequestMapping("/instructor")
public class PrerequisiteController {

    private final PrerequisiteService service;

    public PrerequisiteController(PrerequisiteService service) {
        this.service = service;
    }

    @GetMapping("/prerequisite-options")
    public List<CourseRef> options() {
        return service.options();
    }

    @GetMapping("/courses/{id}/prerequisites")
    public List<PrerequisiteResponse> list(@PathVariable("id") UUID courseId, CurrentUser user) {
        return service.list(courseId, user);
    }

    @PutMapping("/courses/{id}/prerequisites")
    public List<PrerequisiteResponse> replace(@PathVariable("id") UUID courseId,
                                              @Valid @RequestBody PrerequisitesRequest request,
                                              CurrentUser user) {
        return service.replace(courseId, request.courseIds(), user);
    }
}
