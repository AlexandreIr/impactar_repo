package br.com.impactar.course;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.audit.Changes;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.dto.LessonRequest;
import br.com.impactar.course.dto.LessonResponse;
import br.com.impactar.course.dto.MaterialRequest;
import br.com.impactar.course.dto.MaterialResponse;
import br.com.impactar.notice.NoticeKind;
import br.com.impactar.notice.NoticeService;
import br.com.impactar.prerequisite.PrerequisiteStore;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.Ordering;
import br.com.impactar.shared.Text;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Aulas e materiais complementares (área do instrutor). */
@Service
public class LessonEditorService {

    private final LessonRepository lessonRepository;
    private final LessonMaterialRepository materialRepository;
    private final CourseAccessGuard guard;
    private final PrerequisiteStore prerequisiteStore;
    private final NoticeService noticeService;
    private final Clock clock;
    private final AuditLog auditLog;

    public LessonEditorService(LessonRepository lessonRepository,
                               LessonMaterialRepository materialRepository,
                               CourseAccessGuard guard,
                               PrerequisiteStore prerequisiteStore,
                               NoticeService noticeService,
                               Clock clock,
                               AuditLog auditLog) {
        this.lessonRepository = lessonRepository;
        this.materialRepository = materialRepository;
        this.guard = guard;
        this.prerequisiteStore = prerequisiteStore;
        this.noticeService = noticeService;
        this.clock = clock;
        this.auditLog = auditLog;
    }

    // ------------------------------------------------------------------ aulas

    @Transactional
    public LessonResponse addLesson(UUID moduleId, LessonRequest request, CurrentUser user) {
        CourseModule module = guard.module(moduleId, user);
        int nextIndex = lessonRepository.findMaxOrderIndex(moduleId) + 1;
        Lesson lesson = lessonRepository.saveAndFlush(new Lesson(
                module,
                request.title().trim(),
                Text.trimToNull(request.description()),
                normalizeVideoUrl(request.videoUrl()),
                nextIndex));
        completeForConcludedStudents(module.getCourse(), lesson);
        auditLog.record(AuditAction.LESSON_CREATED, lesson.getId(), lesson.getTitle(), inCourse(lesson));
        return LessonResponse.from(lesson);
    }

    /**
     * D14: quem já tinha concluído o curso recebe a aula como concluída e um aviso.
     * Curso despublicado: sem aviso, porque o link ainda não abriria para o aluno.
     */
    private void completeForConcludedStudents(Course course, Lesson lesson) {
        List<UUID> students = prerequisiteStore.completeNewLesson(course.getId(), lesson.getId(), clock.instant());
        if (!students.isEmpty() && course.isPublished()) {
            noticeService.notifyAll(students, NoticeKind.LESSON_ADDED,
                    "Nova aula em " + course.getTitle() + ": " + lesson.getTitle(),
                    "O curso continua concluído para você.",
                    "/cursos/" + course.getId() + "/aulas/" + lesson.getId());
        }
    }

    @Transactional
    public LessonResponse updateLesson(UUID lessonId, LessonRequest request, CurrentUser user) {
        Lesson lesson = guard.lesson(lessonId, user);
        String title = request.title().trim();
        String description = Text.trimToNull(request.description());
        String videoUrl = normalizeVideoUrl(request.videoUrl());
        Changes changes = new Changes()
                .add("título", lesson.getTitle(), title)
                .add("descrição", lesson.getDescription(), description)
                .add("vídeo", lesson.getVideoUrl(), videoUrl);

        lesson.update(title, description, videoUrl);
        if (!changes.isEmpty()) {
            auditLog.record(AuditAction.LESSON_UPDATED, lessonId, title, changes + ". " + inCourse(lesson));
        }
        return LessonResponse.from(lesson);
    }

    @Transactional
    public void deleteLesson(UUID lessonId, CurrentUser user) {
        Lesson lesson = guard.lesson(lessonId, user);
        lessonRepository.delete(lesson);
        lessonRepository.flush();
        auditLog.record(AuditAction.LESSON_DELETED, lessonId, lesson.getTitle(), inCourse(lesson));
    }

    @Transactional
    public void reorderLessons(UUID moduleId, List<UUID> orderedIds, CurrentUser user) {
        guard.module(moduleId, user);
        List<Lesson> lessons = lessonRepository.findByModule_IdOrderByOrderIndexAsc(moduleId);
        Ordering.apply(lessons, orderedIds, Lesson::getId, Lesson::setOrderIndex);
    }

    // ------------------------------------------------------------------ materiais

    @Transactional
    public MaterialResponse addMaterial(UUID lessonId, MaterialRequest request, CurrentUser user) {
        Lesson lesson = guard.lesson(lessonId, user);
        int nextIndex = materialRepository.findMaxOrderIndex(lessonId) + 1;
        LessonMaterial material = materialRepository.save(
                new LessonMaterial(lesson, request.title().trim(), request.url().trim(), nextIndex));
        auditLog.record(AuditAction.MATERIAL_ADDED, material.getId(), material.getTitle(), inLesson(lesson));
        return MaterialResponse.from(material);
    }

    @Transactional
    public void deleteMaterial(UUID materialId, CurrentUser user) {
        LessonMaterial material = guard.material(materialId, user);
        materialRepository.delete(material);
        auditLog.record(AuditAction.MATERIAL_DELETED, materialId, material.getTitle(), inLesson(material.getLesson()));
    }

    private static String inCourse(Lesson lesson) {
        return "Curso: " + lesson.getModule().getCourse().getTitle();
    }

    private static String inLesson(Lesson lesson) {
        return "Aula: " + lesson.getTitle() + ". " + inCourse(lesson);
    }

    /** Vídeo opcional; se informado, guarda a URL canônica do YouTube. */
    static String normalizeVideoUrl(String videoUrl) {
        String value = Text.trimToNull(videoUrl);
        if (value == null) {
            return null;
        }
        return YouTube.extractVideoId(value)
                .map(YouTube::canonicalUrl)
                .orElseThrow(() -> ApiException.badRequest(
                        "Link do YouTube inválido. Use o link do vídeo (ex.: https://www.youtube.com/watch?v=...)."));
    }
}
