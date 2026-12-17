package br.com.impactar.learning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.certificate.CertificateIssuer;
import br.com.impactar.certificate.CertificateRepository;
import br.com.impactar.course.Course;
import br.com.impactar.course.CourseModule;
import br.com.impactar.course.CourseRepository;
import br.com.impactar.course.Lesson;
import br.com.impactar.course.LessonRepository;
import br.com.impactar.learning.dto.ContinueLearningResponse;
import br.com.impactar.prerequisite.PrerequisiteService;
import br.com.impactar.prerequisite.dto.CourseRef;
import br.com.impactar.quiz.QuizStore;
import br.com.impactar.trail.TrailEnrollmentRepository;
import br.com.impactar.trail.TrailRepository;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** "Continue de onde parou" na home (S4-02): vale na primeira vez e na revisão. */
class LearningServiceResumeTest {

    private final CourseRepository courseRepository = mock(CourseRepository.class);
    private final EnrollmentRepository enrollmentRepository = mock(EnrollmentRepository.class);
    private final LessonProgressRepository progressRepository = mock(LessonProgressRepository.class);
    private final TrailRepository trailRepository = mock(TrailRepository.class);
    private final TrailEnrollmentRepository trailEnrollmentRepository = mock(TrailEnrollmentRepository.class);
    private final ProgressCalculator progressCalculator = mock(ProgressCalculator.class);
    private final CertificateRepository certificateRepository = mock(CertificateRepository.class);
    private final PrerequisiteService prerequisiteService = mock(PrerequisiteService.class);
    private final LearningService service = new LearningService(
            courseRepository, mock(LessonRepository.class), enrollmentRepository, progressRepository,
            trailRepository, trailEnrollmentRepository, progressCalculator,
            mock(CertificateIssuer.class), certificateRepository, prerequisiteService,
            mock(QuizStore.class), Clock.systemUTC());

    private final CurrentUser ana = new CurrentUser(UUID.randomUUID(), Role.STUDENT);
    private final User instructor = new User("Instrutora", "instrutora@impactar.com.br", "hash", Role.INSTRUCTOR);
    private final UUID finishedId = UUID.randomUUID();
    private final UUID ongoingId = UUID.randomUUID();
    private Course finished;
    private Course ongoing;
    private LessonProgress review;
    private LessonProgress pending;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(instructor, "id", UUID.randomUUID());
        finished = course("Curso concluído", finishedId);
        ongoing = course("Curso em andamento", ongoingId);
        review = progress(finished, "Aula revista", true, 754, Instant.parse("2026-12-17T12:00:00Z"));
        pending = progress(ongoing, "Aula em andamento", false, 60, Instant.parse("2026-12-16T12:00:00Z"));

        when(courseRepository.findByPublishedTrueOrderByTitleAsc()).thenReturn(List.of(finished, ongoing));
        when(enrollmentRepository.findCourseIdsByUserId(ana.id())).thenReturn(Set.of(finishedId, ongoingId));
        when(progressCalculator.forCourses(eq(ana.id()), any())).thenReturn(Map.of(
                finishedId, ProgressInfo.of(1, 1), ongoingId, ProgressInfo.of(0, 1)));
        when(prerequisiteService.missing(eq(ana.id()), any(List.class))).thenReturn(Map.of());
        when(certificateRepository.findCertifiedCourseIds(ana.id())).thenReturn(Set.of(finishedId));
        when(certificateRepository.findCertifiedTrailIds(ana.id())).thenReturn(Set.of());
        when(trailEnrollmentRepository.findByUserId(ana.id())).thenReturn(List.of());
        when(trailRepository.findByPublishedTrueOrderByTitleAsc()).thenReturn(List.of());
        when(progressRepository.findTop10ByUserIdOrderByUpdatedAtDesc(ana.id())).thenReturn(List.of(review, pending));
        when(progressRepository.findByUserIdAndCourseId(ana.id(), finishedId)).thenReturn(List.of(review));
        when(progressRepository.findByUserIdAndCourseId(ana.id(), ongoingId)).thenReturn(List.of(pending));
    }

    @Test
    void reviewOfACompletedCourseIsOfferedWithThePosition() {
        ContinueLearningResponse card = service.home(ana).continueLearning();

        assertEquals(finishedId, card.courseId());
        assertEquals("Aula revista", card.resume().lessonTitle());
        assertTrue(card.resume().lessonCompleted());
        assertEquals(754, card.resume().positionSeconds());
        assertNull(card.resume().nextLessonId());
    }

    @Test
    void lockedCourseIsSkipped() {
        when(prerequisiteService.missing(eq(ana.id()), any(List.class)))
                .thenReturn(Map.of(finishedId, List.of(new CourseRef(UUID.randomUUID(), "Curso A"))));

        assertEquals(ongoingId, service.home(ana).continueLearning().courseId());
    }

    @Test
    void unpublishedCourseIsSkipped() {
        finished.setPublished(false);

        assertEquals(ongoingId, service.home(ana).continueLearning().courseId());
    }

    @Test
    void lessonsNeverOpenedDoNotShowTheCard() {
        ReflectionTestUtils.setField(review, "updatedAt", LessonProgress.NEVER_SEEN);
        when(progressRepository.findTop10ByUserIdOrderByUpdatedAtDesc(ana.id())).thenReturn(List.of(review));

        assertNull(service.home(ana).continueLearning());
    }

    private Course course(String title, UUID id) {
        Course course = new Course(instructor, title, null, null, 10);
        course.setPublished(true);
        ReflectionTestUtils.setField(course, "id", id);
        return course;
    }

    private LessonProgress progress(Course course, String title, boolean completed, int position, Instant updatedAt) {
        CourseModule module = new CourseModule(course, "Módulo", 0);
        Lesson lesson = new Lesson(module, title, null, null, 0);
        ReflectionTestUtils.setField(lesson, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(module, "lessons", List.of(lesson));
        ReflectionTestUtils.setField(course, "modules", List.of(module));
        LessonProgress entry = new LessonProgress(ana.id(), lesson);
        entry.updatePosition(position);
        if (completed) {
            entry.complete();
        }
        ReflectionTestUtils.setField(entry, "updatedAt", updatedAt);
        return entry;
    }
}
