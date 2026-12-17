package br.com.impactar.learning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import br.com.impactar.course.Course;
import br.com.impactar.course.CourseModule;
import br.com.impactar.course.Lesson;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ResumeResolverTest {

    private final UUID userId = UUID.randomUUID();
    private Lesson first;
    private Lesson second;
    private Lesson third;
    private List<Lesson> lessons;
    private final Map<UUID, LessonProgress> progress = new HashMap<>();

    @BeforeEach
    void setUp() {
        User instructor = new User("Instrutor", "instrutor@impactar.com.br", "hash", Role.INSTRUCTOR);
        CourseModule module = new CourseModule(new Course(instructor, "Curso", null, null, 10), "Módulo", 0);
        first = lesson(module, "Aula 1", 0);
        second = lesson(module, "Aula 2", 1);
        third = lesson(module, "Aula 3", 2);
        lessons = List.of(first, second, third);
    }

    @Test
    void emptyCourseHasNoResumeLesson() {
        assertTrue(ResumeResolver.resolve(List.of(), Map.of()).isEmpty());
    }

    @Test
    void newStudentStartsAtFirstLesson() {
        ResumePoint resume = resolve();

        assertEquals(first.getId(), resume.lessonId());
        assertFalse(resume.started());
        assertEquals(0, resume.positionSeconds());
        assertNull(resume.nextLessonId());
    }

    @Test
    void resumesLastSeenLessonAtTheSavedPosition() {
        record(first, true, 300, Instant.parse("2026-11-20T10:00:00Z"));
        record(third, false, 120, Instant.parse("2026-11-21T10:00:00Z"));

        ResumePoint resume = resolve();

        assertEquals(third.getId(), resume.lessonId());
        assertTrue(resume.started());
        assertFalse(resume.lessonCompleted());
        assertEquals(120, resume.positionSeconds());
        assertNull(resume.nextLessonId());
    }

    @Test
    void completedLastLessonIsKeptAndNextPendingIsOffered() {
        record(first, true, 0, Instant.parse("2026-11-20T10:00:00Z"));
        record(second, true, 90, Instant.parse("2026-11-21T10:00:00Z"));

        ResumePoint resume = resolve();

        assertEquals(second.getId(), resume.lessonId());
        assertTrue(resume.lessonCompleted());
        assertEquals(90, resume.positionSeconds());
        assertEquals(third.getId(), resume.nextLessonId());
        assertEquals("Aula 3", resume.nextLessonTitle());
    }

    @Test
    void reviewingAnOldLessonResumesItAndNotTheFirstPending() {
        record(first, true, 45, Instant.parse("2026-11-22T10:00:00Z"));
        record(second, true, 0, Instant.parse("2026-11-21T10:00:00Z"));

        ResumePoint resume = resolve();

        assertEquals(first.getId(), resume.lessonId());
        assertEquals(third.getId(), resume.nextLessonId());
    }

    @Test
    void nextPendingMayBeALessonLeftBehind() {
        record(second, true, 0, Instant.parse("2026-11-20T10:00:00Z"));
        record(third, true, 0, Instant.parse("2026-11-21T10:00:00Z"));

        assertEquals(first.getId(), resolve().nextLessonId());
    }

    @Test
    void completedCourseResumesTheLastReviewedLesson() {
        record(first, true, 0, Instant.parse("2026-11-20T10:00:00Z"));
        record(second, true, 200, Instant.parse("2026-11-23T11:00:00Z"));
        record(third, true, 0, Instant.parse("2026-11-20T12:00:00Z"));

        ResumePoint resume = resolve();

        assertEquals(second.getId(), resume.lessonId());
        assertEquals(200, resume.positionSeconds());
        assertNull(resume.nextLessonId());
    }

    @Test
    void newLessonNeverOpenedIsNotTheLastSeen() {
        record(first, true, 0, Instant.parse("2026-11-20T10:00:00Z"));
        record(second, true, 0, Instant.parse("2026-11-20T11:00:00Z"));
        record(third, true, 0, LessonProgress.NEVER_SEEN);

        assertEquals(second.getId(), resolve().lessonId());
    }

    @Test
    void onlyNeverOpenedLessonsStartsAtTheFirst() {
        record(third, true, 0, LessonProgress.NEVER_SEEN);

        ResumePoint resume = resolve();

        assertEquals(first.getId(), resume.lessonId());
        assertFalse(resume.started());
    }

    private ResumePoint resolve() {
        return ResumeResolver.resolve(lessons, progress).orElseThrow();
    }

    private Lesson lesson(CourseModule module, String title, int orderIndex) {
        Lesson lesson = new Lesson(module, title, null, null, orderIndex);
        ReflectionTestUtils.setField(lesson, "id", UUID.randomUUID());
        return lesson;
    }

    private void record(Lesson lesson, boolean completed, int positionSeconds, Instant updatedAt) {
        LessonProgress entry = new LessonProgress(userId, lesson);
        entry.updatePosition(positionSeconds);
        if (completed) {
            entry.complete();
        }
        ReflectionTestUtils.setField(entry, "updatedAt", updatedAt);
        progress.put(lesson.getId(), entry);
    }
}
