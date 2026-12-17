package br.com.impactar.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.dto.LessonRequest;
import br.com.impactar.notice.NoticeKind;
import br.com.impactar.notice.NoticeService;
import br.com.impactar.prerequisite.PrerequisiteStore;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class LessonEditorServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-12T12:00:00Z");

    private final CourseModuleRepository moduleRepository = mock(CourseModuleRepository.class);
    private final LessonRepository lessonRepository = mock(LessonRepository.class);
    private final LessonMaterialRepository materialRepository = mock(LessonMaterialRepository.class);
    private final PrerequisiteStore prerequisiteStore = mock(PrerequisiteStore.class);
    private final NoticeService noticeService = mock(NoticeService.class);
    private final LessonEditorService service = new LessonEditorService(
            lessonRepository, materialRepository,
            new CourseAccessGuard(mock(CourseRepository.class), moduleRepository, lessonRepository, materialRepository),
            prerequisiteStore, noticeService, Clock.fixed(NOW, ZoneOffset.UTC), mock(AuditLog.class));

    private final CurrentUser owner = new CurrentUser(UUID.randomUUID(), Role.INSTRUCTOR);
    private final UUID moduleId = UUID.randomUUID();
    private final UUID lessonId = UUID.randomUUID();
    private Course course;

    @BeforeEach
    void setUp() {
        User instructor = new User("Instrutora", "instrutora@impactar.com.br", "hash", Role.INSTRUCTOR);
        ReflectionTestUtils.setField(instructor, "id", owner.id());
        course = new Course(instructor, "Didática", null, null, 20);
        course.setPublished(true);
        ReflectionTestUtils.setField(course, "id", UUID.randomUUID());
        CourseModule module = new CourseModule(course, "Módulo", 0);
        ReflectionTestUtils.setField(module, "id", moduleId);
        when(moduleRepository.findById(moduleId)).thenReturn(Optional.of(module));
        when(lessonRepository.saveAndFlush(any())).thenAnswer(inv -> {
            Lesson lesson = inv.getArgument(0);
            ReflectionTestUtils.setField(lesson, "id", lessonId);
            return lesson;
        });
    }

    @Test
    void newLessonIsCompletedAndNotifiedForStudentsWhoConcludedTheCourse() {
        List<UUID> students = List.of(UUID.randomUUID(), UUID.randomUUID());
        when(prerequisiteStore.completeNewLesson(course.getId(), lessonId, NOW)).thenReturn(students);

        service.addLesson(moduleId, new LessonRequest("Combinados", null, null), owner);

        verify(noticeService).notifyAll(students, NoticeKind.LESSON_ADDED, "Nova aula em Didática: Combinados",
                "O curso continua concluído para você.",
                "/cursos/" + course.getId() + "/aulas/" + lessonId);
    }

    @Test
    void unpublishedCourseCompletesTheLessonWithoutNotice() {
        course.setPublished(false);
        when(prerequisiteStore.completeNewLesson(course.getId(), lessonId, NOW))
                .thenReturn(List.of(UUID.randomUUID()));

        service.addLesson(moduleId, new LessonRequest("Combinados", null, null), owner);

        verify(prerequisiteStore).completeNewLesson(course.getId(), lessonId, NOW);
        verify(noticeService, never()).notifyAll(any(), any(), anyString(), any(), any());
    }

    @Test
    void videoUrlIsOptional() {
        assertNull(LessonEditorService.normalizeVideoUrl(null));
        assertNull(LessonEditorService.normalizeVideoUrl("   "));
    }

    @Test
    void videoUrlIsStoredInCanonicalForm() {
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                LessonEditorService.normalizeVideoUrl("https://youtu.be/dQw4w9WgXcQ?si=xyz"));
    }

    @Test
    void invalidVideoUrlIsRejected() {
        assertThrows(ApiException.class, () -> LessonEditorService.normalizeVideoUrl("https://vimeo.com/123"));
    }
}
