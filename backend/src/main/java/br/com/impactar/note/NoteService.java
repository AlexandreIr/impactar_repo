package br.com.impactar.note;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.Lesson;
import br.com.impactar.learning.LearningService;
import br.com.impactar.note.dto.CreateNoteRequest;
import br.com.impactar.note.dto.NoteResponse;
import br.com.impactar.shared.ApiException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Anotações privadas das aulas (S4-04).
 * Criar exige acesso à aula. Ler, editar e apagar, não: a anotação continua sendo do usuário
 * mesmo se o curso for despublicado ou bloqueado, ou se a aula for excluída.
 */
@Service
public class NoteService {

    /** A lista vai inteira para o navegador (busca e .docx): o teto só evita abuso. */
    static final int MAX_NOTES_PER_USER = 2_000;

    /** Controles que o Postgres (NUL) ou o XML do .docx não aceitam; mantém tab e quebra de linha. */
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\x00-\\x08\\x0E-\\x1F]");
    /** Inclui a quebra "manual" do Word e a de página, comuns em texto colado. */
    private static final Pattern LINE_BREAKS = Pattern.compile("\\r\\n|[\\r\\x0B\\x0C]");

    private final NoteStore store;
    private final LearningService learningService;
    private final Clock clock;

    public NoteService(NoteStore store, LearningService learningService, Clock clock) {
        this.store = store;
        this.learningService = learningService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> listAll(CurrentUser user) {
        return store.findAll(user.id());
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> listByLesson(UUID lessonId, CurrentUser user) {
        return store.findByLesson(user.id(), lessonId);
    }

    @Transactional
    public NoteResponse create(UUID lessonId, CreateNoteRequest request, CurrentUser user) {
        Lesson lesson = learningService.enrolledLesson(lessonId, user);
        String content = requireText(request.content());
        if (store.count(user.id()) >= MAX_NOTES_PER_USER) {
            throw ApiException.conflict("Você chegou ao limite de 2.000 anotações. Apague alguma para continuar.");
        }
        Integer position = lesson.getVideoUrl() == null ? null : request.positionSeconds();
        UUID id = store.insert(user.id(), lesson, position, content, clock.instant());
        return store.find(user.id(), id).orElseThrow(notFound());
    }

    @Transactional
    public NoteResponse update(UUID noteId, String content, CurrentUser user) {
        if (!store.update(user.id(), noteId, requireText(content), clock.instant())) {
            throw notFound().get();
        }
        return store.find(user.id(), noteId).orElseThrow(notFound());
    }

    @Transactional
    public void delete(UUID noteId, CurrentUser user) {
        if (!store.delete(user.id(), noteId)) {
            throw notFound().get();
        }
    }

    /** Anotação de outro usuário também é 404: não revela que existe. */
    private static Supplier<ApiException> notFound() {
        return () -> ApiException.notFound("Anotação não encontrada.");
    }

    private static String requireText(String content) {
        String clean = clean(content);
        if (clean.isBlank()) {
            throw ApiException.badRequest("Escreva a anotação.");
        }
        return clean;
    }

    static String clean(String content) {
        String lines = LINE_BREAKS.matcher(content).replaceAll("\n");
        return CONTROL_CHARS.matcher(lines).replaceAll("").strip();
    }
}
