package br.com.impactar.note;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.Course;
import br.com.impactar.course.CourseModule;
import br.com.impactar.course.Lesson;
import br.com.impactar.learning.LearningService;
import br.com.impactar.note.dto.CreateNoteRequest;
import br.com.impactar.note.dto.NoteResponse;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class NoteServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T16:00:00Z");

    private final NoteStore store = mock(NoteStore.class);
    private final LearningService learningService = mock(LearningService.class);
    private final NoteService service = new NoteService(store, learningService, Clock.fixed(NOW, ZoneOffset.UTC));

    private final CurrentUser ana = new CurrentUser(UUID.randomUUID(), Role.STUDENT);
    private final UUID lessonId = UUID.randomUUID();
    private final UUID noteId = UUID.randomUUID();

    private static Lesson lesson(String videoUrl) {
        User instructor = new User("Instrutora", "instrutora@impactar.com.br", "hash", Role.INSTRUCTOR);
        Course course = new Course(instructor, "Curso", null, null, 10);
        return new Lesson(new CourseModule(course, "Módulo", 0), "Aula", null, videoUrl, 0);
    }

    private void existingNote() {
        when(store.find(ana.id(), noteId)).thenReturn(Optional.of(new NoteResponse(
                noteId, null, "Curso", "Módulo", null, "Aula", 90, "texto", NOW, NOW)));
    }

    private void assertStatus(HttpStatus status, Runnable action) {
        assertEquals(status, assertThrows(ApiException.class, action::run).getStatus());
    }

    @Test
    void keepsTheVideoMoment() {
        Lesson lesson = lesson("https://www.youtube.com/watch?v=aaaaaaaaaaa");
        when(learningService.enrolledLesson(lessonId, ana)).thenReturn(lesson);
        when(store.insert(ana.id(), lesson, 90, "texto", NOW)).thenReturn(noteId);
        existingNote();

        assertEquals(90, service.create(lessonId, new CreateNoteRequest("texto", 90), ana).positionSeconds());
    }

    @Test
    void lessonWithoutVideoHasNoMoment() {
        Lesson lesson = lesson(null);
        when(learningService.enrolledLesson(lessonId, ana)).thenReturn(lesson);
        when(store.insert(ana.id(), lesson, null, "texto", NOW)).thenReturn(noteId);
        existingNote();

        service.create(lessonId, new CreateNoteRequest("texto", 90), ana);

        verify(store).insert(ana.id(), lesson, null, "texto", NOW);
    }

    @Test
    void cannotCreateWithoutAccessToTheLesson() {
        when(learningService.enrolledLesson(lessonId, ana)).thenThrow(ApiException.forbidden("Conclua antes: Curso A."));

        assertStatus(HttpStatus.FORBIDDEN, () -> service.create(lessonId, new CreateNoteRequest("x", 1), ana));
        verifyNoInteractions(store);
    }

    @Test
    void refusesBeyondTheLimitAndTextWithOnlyControlCharacters() {
        when(learningService.enrolledLesson(lessonId, ana)).thenReturn(lesson(null));
        when(store.count(ana.id())).thenReturn((long) NoteService.MAX_NOTES_PER_USER);

        assertStatus(HttpStatus.CONFLICT, () -> service.create(lessonId, new CreateNoteRequest("x", null), ana));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.create(lessonId, new CreateNoteRequest("\u0007", null), ana));
        verify(store, never()).insert(any(), any(), any(), any(), any());
    }

    @Test
    void noteOfAnotherUserIsNotFoundAndEditingNeedsNoAccessToTheLesson() {
        assertStatus(HttpStatus.NOT_FOUND, () -> service.update(noteId, "x", ana));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.delete(noteId, ana));

        when(store.update(ana.id(), noteId, "novo", NOW)).thenReturn(true);
        existingNote();
        service.update(noteId, " novo ", ana);
        verifyNoInteractions(learningService);
    }

    @Test
    void pastedControlCharactersAreRemovedAndLineBreaksNormalized() {
        assertEquals("a\nb\nc\td", NoteService.clean("a\r\nb\u000Bc\td\u0000\u0007"));
    }
}
