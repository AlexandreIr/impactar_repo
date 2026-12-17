package br.com.impactar.learning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.auth.CurrentUser;
import br.com.impactar.certificate.CertificateIssuer;
import br.com.impactar.certificate.CertificateRepository;
import br.com.impactar.course.Course;
import br.com.impactar.course.CourseModule;
import br.com.impactar.course.CourseRepository;
import br.com.impactar.course.Lesson;
import br.com.impactar.course.LessonRepository;
import br.com.impactar.learning.dto.StudentCourseResponse;
import br.com.impactar.prerequisite.PrerequisiteService;
import br.com.impactar.prerequisite.dto.CourseRef;
import br.com.impactar.quiz.QuizStore;
import br.com.impactar.shared.ApiException;
import br.com.impactar.trail.TrailEnrollmentRepository;
import br.com.impactar.trail.TrailRepository;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

/** Bloqueio por pré-requisito (S3-05, D13): matrícula e as rotas da aula. */
class LearningServiceLockTest {

    private final CourseRepository courseRepository = mock(CourseRepository.class);
    private final LessonRepository lessonRepository = mock(LessonRepository.class);
    private final EnrollmentRepository enrollmentRepository = mock(EnrollmentRepository.class);
    private final LessonProgressRepository progressRepository = mock(LessonProgressRepository.class);
    private final PrerequisiteService prerequisiteService = mock(PrerequisiteService.class);
    private final LearningService service = new LearningService(
            courseRepository, lessonRepository, enrollmentRepository, progressRepository,
            mock(TrailRepository.class), mock(TrailEnrollmentRepository.class), mock(ProgressCalculator.class),
            mock(CertificateIssuer.class), mock(CertificateRepository.class), prerequisiteService,
            mock(QuizStore.class), Clock.systemUTC());

    private final CurrentUser ana = new CurrentUser(UUID.randomUUID(), Role.STUDENT);
    private final UUID courseId = UUID.randomUUID();
    private final UUID lessonId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        User instructor = new User("Instrutora", "instrutora@impactar.com.br", "hash", Role.INSTRUCTOR);
        ReflectionTestUtils.setField(instructor, "id", UUID.randomUUID());
        Course course = new Course(instructor, "Curso B", null, null, 10);
        course.setPublished(true);
        ReflectionTestUtils.setField(course, "id", courseId);
        Lesson lesson = new Lesson(new CourseModule(course, "Módulo", 0), "Aula", null, null, 0);
        ReflectionTestUtils.setField(lesson, "id", lessonId);

        when(courseRepository.findById(courseId)).thenReturn(Optional.of(course));
        when(lessonRepository.findById(lessonId)).thenReturn(Optional.of(lesson));
        when(progressRepository.findByUserIdAndLesson_Id(ana.id(), lessonId))
                .thenReturn(Optional.of(new LessonProgress(ana.id(), lesson)));
        when(progressRepository.findByUserIdAndCourseId(ana.id(), courseId)).thenReturn(List.of());
        when(prerequisiteService.missing(ana.id(), courseId))
                .thenReturn(List.of(new CourseRef(UUID.randomUUID(), "Curso A")));
    }

    private void assertLocked(HttpStatus status, Runnable action) {
        ApiException ex = assertThrows(ApiException.class, action::run);
        assertEquals(status, ex.getStatus());
        assertEquals("Conclua antes: Curso A.", ex.getMessage());
    }

    @Test
    void enrollInLockedCourseIsRejected() {
        assertLocked(HttpStatus.CONFLICT, () -> service.enroll(courseId, ana));
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void lessonRoutesAreBlockedEvenWhenEnrolledThroughATrail() {
        when(enrollmentRepository.existsByUserIdAndCourse_Id(ana.id(), courseId)).thenReturn(true);

        assertLocked(HttpStatus.FORBIDDEN, () -> service.lesson(lessonId, ana));
        assertLocked(HttpStatus.FORBIDDEN, () -> service.savePosition(lessonId, 30, ana));
        assertLocked(HttpStatus.FORBIDDEN, () -> service.complete(lessonId, ana));
    }

    @Test
    void coursePageStaysVisibleAndShowsWhatIsMissing() {
        StudentCourseResponse response = service.course(courseId, ana);

        assertTrue(response.locked());
        assertEquals("Curso A", response.missingPrerequisites().getFirst().title());
    }

    @Test
    void unlockedLessonOpens() {
        when(enrollmentRepository.existsByUserIdAndCourse_Id(ana.id(), courseId)).thenReturn(true);
        when(prerequisiteService.missing(ana.id(), courseId)).thenReturn(List.of());

        assertEquals("Aula", service.lesson(lessonId, ana).title());
    }
}
