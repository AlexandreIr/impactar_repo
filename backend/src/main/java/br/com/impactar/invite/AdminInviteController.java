package br.com.impactar.invite;

import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.invite.dto.CreateInviteRequest;
import br.com.impactar.invite.dto.CreatedInviteResponse;
import br.com.impactar.invite.dto.InviteResponse;
import br.com.impactar.shared.PageResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
 * POST  /api/admin/invites               -> convite + link (única vez)
 * GET   /api/admin/invites?page=
 * PATCH /api/admin/invites/{id}/revoke
 */
@RestController
@RequestMapping("/admin/invites")
public class AdminInviteController {

    private final InviteService service;

    public AdminInviteController(InviteService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedInviteResponse create(@Valid @RequestBody CreateInviteRequest request, CurrentUser admin) {
        return service.create(request, admin);
    }

    @GetMapping
    public PageResponse<InviteResponse> list(@RequestParam(name = "page", defaultValue = "0") int page) {
        return service.list(page);
    }

    @PatchMapping("/{id}/revoke")
    public InviteResponse revoke(@PathVariable("id") UUID id) {
        return service.revoke(id);
    }
}
