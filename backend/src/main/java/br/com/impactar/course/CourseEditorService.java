package br.com.impactar.course;

import java.util.List;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.audit.Changes;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.dto.CourseDetailResponse;
import br.com.impactar.course.dto.CourseRequest;
import br.com.impactar.course.dto.CourseSummaryResponse;
import br.com.impactar.course.dto.ModuleResponse;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.Ordering;
import br.com.impactar.shared.Text;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cursos e módulos (área do instrutor). Admin enxerga e edita todos os cursos. */
@Service
public class CourseEditorService {

    private final CourseRepository courseRepository;
    private final CourseModuleRepository moduleRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final CourseAccessGuard guard;
    private final AuditLog auditLog;

    public CourseEditorService(CourseRepository courseRepository,
                               CourseModuleRepository moduleRepository,
                               LessonRepository lessonRepository,
                               UserRepository userRepository,
                               CourseAccessGuard guard,
                               AuditLog auditLog) {
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.lessonRepository = lessonRepository;
        this.userRepository = userRepository;
        this.guard = guard;
        this.auditLog = auditLog;
    }

    // ------------------------------------------------------------------ cursos

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> listCourses(CurrentUser user) {
        List<Course> courses = user.isAdmin()
                ? courseRepository.findAllByOrderByUpdatedAtDesc()
                : courseRepository.findByInstructor_IdOrderByUpdatedAtDesc(user.id());
        return courses.stream().map(CourseSummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CourseDetailResponse getCourse(UUID courseId, CurrentUser user) {
        return CourseDetailResponse.from(guard.course(courseId, user));
    }

    @Transactional
    public CourseDetailResponse createCourse(CourseRequest request, CurrentUser user) {
        User instructor = userRepository.getReferenceById(user.id());
        Course course = courseRepository.save(new Course(
                instructor,
                request.title().trim(),
                Text.trimToNull(request.description()),
                Text.trimToNull(request.thumbnailUrl()),
                request.workloadHours()));
        applySigner(course, request, user);
        auditLog.record(AuditAction.COURSE_CREATED, course.getId(), course.getTitle(), null);
        return CourseDetailResponse.from(course);
    }

    @Transactional
    public CourseDetailResponse updateCourse(UUID courseId, CourseRequest request, CurrentUser user) {
        Course course = guard.course(courseId, user);
        String title = request.title().trim();
        String description = Text.trimToNull(request.description());
        String thumbnailUrl = Text.trimToNull(request.thumbnailUrl());
        Changes changes = new Changes()
                .add("título", course.getTitle(), title)
                .add("descrição", course.getDescription(), description)
                .add("imagem", course.getThumbnailUrl(), thumbnailUrl)
                .add("carga horária", course.getWorkloadHours(), request.workloadHours());
        String signerName = course.getSignerName();
        String signerRole = course.getSignerRole();

        course.update(title, description, thumbnailUrl, request.workloadHours());
        applySigner(course, request, user);

        changes.add("nome do signatário", signerName, course.getSignerName())
                .add("cargo do signatário", signerRole, course.getSignerRole());
        if (!changes.isEmpty()) {
            auditLog.record(AuditAction.COURSE_UPDATED, courseId, title, changes.toString());
        }
        return CourseDetailResponse.from(course);
    }

    /** Signatário do certificado: só o admin define (S2-01). Pedido de instrutor mantém o atual. */
    private static void applySigner(Course course, CourseRequest request, CurrentUser user) {
        if (user.isAdmin()) {
            course.setSigner(Text.trimToNull(request.signerName()), Text.trimToNull(request.signerRole()));
        }
    }

    @Transactional
    public CourseDetailResponse setPublished(UUID courseId, boolean published, CurrentUser user) {
        Course course = guard.course(courseId, user);

        if (published) {
            if (course.getWorkloadHours() == null) {
                throw ApiException.badRequest("Informe a carga horária antes de publicar.");
            }
            if (lessonRepository.countByModule_Course_IdAndVideoUrlIsNotNull(courseId) == 0) {
                throw ApiException.badRequest("Para publicar, o curso precisa de pelo menos uma aula com vídeo.");
            }
        }

        if (course.isPublished() != published) {
            auditLog.record(published ? AuditAction.COURSE_PUBLISHED : AuditAction.COURSE_UNPUBLISHED,
                    courseId, course.getTitle(), null);
        }
        course.setPublished(published);
        return CourseDetailResponse.from(course);
    }

    @Transactional
    public void deleteCourse(UUID courseId, CurrentUser user) {
        Course course = guard.course(courseId, user);
        if (course.isPublished()) {
            throw ApiException.badRequest("Despublique o curso antes de excluí-lo.");
        }
        courseRepository.delete(course);
        courseRepository.flush();   // erros de integridade (ex.: certificado emitido) viram 409 aqui
        auditLog.record(AuditAction.COURSE_DELETED, courseId, course.getTitle(), null);
    }

    // ------------------------------------------------------------------ módulos

    @Transactional
    public ModuleResponse addModule(UUID courseId, String title, CurrentUser user) {
        Course course = guard.course(courseId, user);
        int nextIndex = moduleRepository.findMaxOrderIndex(courseId) + 1;
        CourseModule module = moduleRepository.save(new CourseModule(course, title.trim(), nextIndex));
        auditLog.record(AuditAction.MODULE_CREATED, module.getId(), module.getTitle(), inCourse(course));
        return ModuleResponse.from(module);
    }

    @Transactional
    public ModuleResponse renameModule(UUID moduleId, String title, CurrentUser user) {
        CourseModule module = guard.module(moduleId, user);
        String previous = module.getTitle();
        module.setTitle(title.trim());
        if (!previous.equals(module.getTitle())) {
            auditLog.record(AuditAction.MODULE_RENAMED, moduleId, module.getTitle(),
                    "Antes: " + previous + ". " + inCourse(module.getCourse()));
        }
        return ModuleResponse.from(module);
    }

    @Transactional
    public void deleteModule(UUID moduleId, CurrentUser user) {
        CourseModule module = guard.module(moduleId, user);
        moduleRepository.delete(module);
        moduleRepository.flush();
        auditLog.record(AuditAction.MODULE_DELETED, moduleId, module.getTitle(), inCourse(module.getCourse()));
    }

    private static String inCourse(Course course) {
        return "Curso: " + course.getTitle();
    }

    @Transactional
    public void reorderModules(UUID courseId, List<UUID> orderedIds, CurrentUser user) {
        guard.course(courseId, user);
        List<CourseModule> modules = moduleRepository.findByCourse_IdOrderByOrderIndexAsc(courseId);
        Ordering.apply(modules, orderedIds, CourseModule::getId, CourseModule::setOrderIndex);
    }
}
