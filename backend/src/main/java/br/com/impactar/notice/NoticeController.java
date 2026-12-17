package br.com.impactar.notice;

import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.notice.dto.NoticeResponse;
import br.com.impactar.notice.dto.UnreadCountResponse;
import br.com.impactar.shared.PageResponse;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Todos os perfis; cada usuário só acessa os próprios avisos.
 *
 * GET  /api/notices?page=          -> 20 por página, mais novos primeiro
 * GET  /api/notices/unread-count   -> { count }
 * POST /api/notices/{id}/read      -> 204 (aviso de outro usuário: 404)
 * POST /api/notices/read-all       -> 204
 */
@RestController
@RequestMapping("/notices")
public class NoticeController {

    private final NoticeService service;

    public NoticeController(NoticeService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<NoticeResponse> list(@RequestParam(name = "page", defaultValue = "0") int page,
                                             CurrentUser user) {
        return service.list(user, page);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(CurrentUser user) {
        return new UnreadCountResponse(service.unreadCount(user));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable("id") UUID id, CurrentUser user) {
        service.markRead(id, user);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(CurrentUser user) {
        service.markAllRead(user);
    }
}
