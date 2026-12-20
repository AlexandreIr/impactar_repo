package br.com.impactar.privacy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.privacy.dto.DeletionRequestResponse;
import br.com.impactar.privacy.dto.DeletionStatusResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Titular (qualquer perfil, sempre sobre os próprios dados):
 * GET    /api/privacy/me/export              -> arquivo JSON com os dados
 * GET    /api/privacy/me/deletion-request    -> { pending, requestedAt }
 * POST   /api/privacy/me/deletion-request    -> abre o pedido (repetir não duplica)
 * DELETE /api/privacy/me/deletion-request    -> cancela o pedido aberto
 *
 * ADMIN (/admin/**): não inicia exclusões, só efetiva pedidos abertos (D8).
 * GET    /api/admin/deletion-requests
 * POST   /api/admin/deletion-requests/{id}/complete
 */
@RestController
public class PrivacyController {

    private final PrivacyService service;

    public PrivacyController(PrivacyService service) {
        this.service = service;
    }

    @GetMapping("/privacy/me/export")
    public ResponseEntity<Map<String, Object>> export(CurrentUser user) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"meus-dados-impactar.json\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.export(user.id()));
    }

    @GetMapping("/privacy/me/deletion-request")
    public DeletionStatusResponse status(CurrentUser user) {
        return service.status(user.id());
    }

    @PostMapping("/privacy/me/deletion-request")
    @ResponseStatus(HttpStatus.CREATED)
    public DeletionStatusResponse request(CurrentUser user) {
        return service.request(user.id());
    }

    @DeleteMapping("/privacy/me/deletion-request")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(CurrentUser user) {
        service.cancel(user.id());
    }

    @GetMapping("/admin/deletion-requests")
    public List<DeletionRequestResponse> pending() {
        return service.pending();
    }

    @PostMapping("/admin/deletion-requests/{id}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@PathVariable("id") UUID requestId, CurrentUser admin) {
        service.complete(requestId, admin.id());
    }
}
