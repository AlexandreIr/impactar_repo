package br.com.impactar.trail.assignment;

import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.shared.PageResponse;
import br.com.impactar.trail.assignment.dto.AssignmentRequest;
import br.com.impactar.trail.assignment.dto.AssignmentResponse;
import br.com.impactar.trail.assignment.dto.AssignmentResult;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Somente ADMIN (regra /admin/**).
 *
 * POST   /api/admin/trails/{id}/assignments/preview          -> contagens, sem gravar
 * POST   /api/admin/trails/{id}/assignments                  -> grava tudo numa transação
 * GET    /api/admin/trails/{id}/assignments?search=&status=&page=
 * DELETE /api/admin/trails/{id}/assignments/{userId}         -> 204
 */
@RestController
@RequestMapping("/admin/trails/{trailId}/assignments")
public class TrailAssignmentController {

    private final TrailAssignmentService service;

    public TrailAssignmentController(TrailAssignmentService service) {
        this.service = service;
    }

    @PostMapping("/preview")
    public AssignmentResult preview(@PathVariable("trailId") UUID trailId,
                                    @Valid @RequestBody AssignmentRequest request) {
        return service.preview(trailId, request);
    }

    @PostMapping
    public AssignmentResult assign(@PathVariable("trailId") UUID trailId,
                                   @Valid @RequestBody AssignmentRequest request,
                                   CurrentUser admin) {
        return service.assign(trailId, request, admin);
    }

    @GetMapping
    public PageResponse<AssignmentResponse> list(@PathVariable("trailId") UUID trailId,
                                                 @RequestParam(name = "search", required = false) String search,
                                                 @RequestParam(name = "status", required = false) AssignmentStatus status,
                                                 @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.list(trailId, search, status, page);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unassign(@PathVariable("trailId") UUID trailId, @PathVariable("userId") UUID userId) {
        service.unassign(trailId, userId);
    }
}
