package br.com.impactar.prerequisite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.Course;
import br.com.impactar.course.CourseAccessGuard;
import br.com.impactar.course.CourseModuleRepository;
import br.com.impactar.course.CourseRepository;
import br.com.impactar.course.LessonMaterialRepository;
import br.com.impactar.course.LessonRepository;
import br.com.impactar.prerequisite.PrerequisiteStore.Edge;
import br.com.impactar.prerequisite.dto.CourseRef;
import br.com.impactar.prerequisite.dto.PrerequisiteResponse;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class PrerequisiteServiceTest {

    private final PrerequisiteStore store = mock(PrerequisiteStore.class);
    private final CourseRepository courseRepository = mock(CourseRepository.class);
    private final PrerequisiteService service = new PrerequisiteService(store, courseRepository,
            new CourseAccessGuard(courseRepository, mock(CourseModuleRepository.class),
                    mock(LessonRepository.class), mock(LessonMaterialRepository.class)), mock(AuditLog.class));

    private final CurrentUser owner = new CurrentUser(UUID.randomUUID(), Role.INSTRUCTOR);
    private final CurrentUser admin = new CurrentUser(UUID.randomUUID(), Role.ADMIN);
    private Course a;
    private Course b;
    private Course c;

    @BeforeEach
    void setUp() {
        a = course("A");
        b = course("B");
        c = course("C");
        when(courseRepository.findAllById(any())).thenReturn(List.of(a, b, c));
        when(store.list(any())).thenReturn(List.of());
        when(store.edges()).thenReturn(List.of());
    }

    private Course course(String title) {
        User instructor = new User("Instrutora", "instrutora@impactar.com.br", "hash", Role.INSTRUCTOR);
        ReflectionTestUtils.setField(instructor, "id", owner.id());
        Course course = new Course(instructor, title, null, null, 10);
        course.setPublished(true);
        ReflectionTestUtils.setField(course, "id", UUID.randomUUID());
        when(courseRepository.findById(course.getId())).thenReturn(Optional.of(course));
        return course;
    }

    private ApiException rejected(Course course, List<UUID> required, CurrentUser user) {
        ApiException ex = assertThrows(ApiException.class, () -> service.replace(course.getId(), required, user));
        verify(store, never()).replace(any(), any());
        return ex;
    }

    @Test
    void ownerAndAdminCanReplaceThePrerequisites() {
        service.replace(b.getId(), List.of(a.getId(), a.getId()), owner);
        service.replace(c.getId(), List.of(a.getId(), b.getId()), admin);

        verify(store).replace(b.getId(), Set.of(a.getId()));
        verify(store).replace(c.getId(), Set.of(a.getId(), b.getId()));
    }

    @Test
    void otherInstructorCannotChangeThePrerequisites() {
        CurrentUser other = new CurrentUser(UUID.randomUUID(), Role.INSTRUCTOR);
        assertEquals(HttpStatus.NOT_FOUND, rejected(b, List.of(a.getId()), other).getStatus());
    }

    @Test
    void courseCannotRequireItself() {
        assertEquals(HttpStatus.BAD_REQUEST, rejected(a, List.of(a.getId()), owner).getStatus());
    }

    @Test
    void directCycleIsRejectedWithThePath() {
        when(store.edges()).thenReturn(List.of(new Edge(b.getId(), a.getId())));

        ApiException ex = rejected(a, List.of(b.getId()), owner);

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertTrue(ex.getMessage().contains("A → B → A"), ex.getMessage());
    }

    @Test
    void indirectCycleIsRejectedWithThePath() {
        when(store.edges()).thenReturn(List.of(new Edge(c.getId(), b.getId()), new Edge(b.getId(), a.getId())));

        ApiException ex = rejected(a, List.of(c.getId()), owner);

        assertTrue(ex.getMessage().contains("A → C → B → A"), ex.getMessage());
    }

    @Test
    void currentLinksOfTheCourseAreIgnoredBecauseTheyWillBeReplaced() {
        // A exigia B; agora A deixa de exigir B e B passa a ser exigido por ninguém
        assertTrue(PrerequisiteService.findCycle(a.getId(), List.of(c.getId()),
                List.of(new Edge(a.getId(), b.getId()), new Edge(c.getId(), b.getId()))).isEmpty());
    }

    @Test
    void unpublishedCourseCannotBeAddedButCanStay() {
        a.setPublished(false);
        assertEquals(HttpStatus.BAD_REQUEST, rejected(b, List.of(a.getId()), owner).getStatus());

        when(store.list(b.getId())).thenReturn(List.of(new PrerequisiteResponse(a.getId(), "A", false)));
        service.replace(b.getId(), List.of(a.getId()), owner);
        verify(store).replace(b.getId(), Set.of(a.getId()));
    }

    @Test
    void messageListsEveryMissingCourse() {
        assertEquals("Conclua antes: A, B.", PrerequisiteService.message(
                List.of(new CourseRef(a.getId(), "A"), new CourseRef(b.getId(), "B"))));
    }
}
