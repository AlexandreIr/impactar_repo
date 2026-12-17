package br.com.impactar.note;

import java.util.List;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.note.dto.CreateNoteRequest;
import br.com.impactar.note.dto.NoteResponse;
import br.com.impactar.note.dto.UpdateNoteRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Todos os perfis; cada usuário só acessa as próprias anotações (D7).
 *
 * GET    /api/learning/notes                -> todas, por curso e aula (aba "Anotações")
 * GET    /api/learning/lessons/{id}/notes   -> da aula, na ordem do vídeo
 * POST   /api/learning/lessons/{id}/notes   -> { content, positionSeconds }
 * PUT    /api/learning/notes/{id}           -> { content }
 * DELETE /api/learning/notes/{id}
 */
@RestController
@RequestMapping("/learning")
public class NoteController {

    private final NoteService service;

    public NoteController(NoteService service) {
        this.service = service;
    }

    @GetMapping("/notes")
    public List<NoteResponse> listAll(CurrentUser user) {
        return service.listAll(user);
    }

    @GetMapping("/lessons/{id}/notes")
    public List<NoteResponse> listByLesson(@PathVariable("id") UUID lessonId, CurrentUser user) {
        return service.listByLesson(lessonId, user);
    }

    @PostMapping("/lessons/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse create(@PathVariable("id") UUID lessonId,
                               @Valid @RequestBody CreateNoteRequest request,
                               CurrentUser user) {
        return service.create(lessonId, request, user);
    }

    @PutMapping("/notes/{id}")
    public NoteResponse update(@PathVariable("id") UUID noteId,
                               @Valid @RequestBody UpdateNoteRequest request,
                               CurrentUser user) {
        return service.update(noteId, request.content(), user);
    }

    @DeleteMapping("/notes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") UUID noteId, CurrentUser user) {
        service.delete(noteId, user);
    }
}
