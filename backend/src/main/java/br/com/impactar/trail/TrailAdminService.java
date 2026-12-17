package br.com.impactar.trail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.audit.Changes;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.Course;
import br.com.impactar.course.CourseRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.shared.Text;
import br.com.impactar.trail.dto.TrailAdminDetailResponse;
import br.com.impactar.trail.dto.TrailAdminSummaryResponse;
import br.com.impactar.trail.dto.TrailRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestão de trilhas (somente administradores). */
@Service
public class TrailAdminService {

    private final TrailRepository trailRepository;
    private final TrailCourseRepository trailCourseRepository;
    private final CourseRepository courseRepository;
    private final AuditLog auditLog;

    public TrailAdminService(TrailRepository trailRepository,
                             TrailCourseRepository trailCourseRepository,
                             CourseRepository courseRepository,
                             AuditLog auditLog) {
        this.trailRepository = trailRepository;
        this.trailCourseRepository = trailCourseRepository;
        this.courseRepository = courseRepository;
        this.auditLog = auditLog;
    }

    @Transactional(readOnly = true)
    public List<TrailAdminSummaryResponse> list() {
        return trailRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(TrailAdminSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TrailAdminDetailResponse get(UUID trailId) {
        return TrailAdminDetailResponse.from(findTrail(trailId));
    }

    @Transactional
    public TrailAdminDetailResponse create(TrailRequest request, CurrentUser admin) {
        Trail trail = trailRepository.save(new Trail(
                request.title().trim(),
                Text.trimToNull(request.description()),
                Text.trimToNull(request.thumbnailUrl()),
                admin.id()));
        trail.setSigner(Text.trimToNull(request.signerName()), Text.trimToNull(request.signerRole()));
        auditLog.record(AuditAction.TRAIL_CREATED, trail.getId(), trail.getTitle(), null);
        return TrailAdminDetailResponse.from(trail);
    }

    @Transactional
    public TrailAdminDetailResponse update(UUID trailId, TrailRequest request) {
        Trail trail = findTrail(trailId);
        String title = request.title().trim();
        String description = Text.trimToNull(request.description());
        String thumbnailUrl = Text.trimToNull(request.thumbnailUrl());
        String signerName = Text.trimToNull(request.signerName());
        String signerRole = Text.trimToNull(request.signerRole());
        Changes changes = new Changes()
                .add("título", trail.getTitle(), title)
                .add("descrição", trail.getDescription(), description)
                .add("imagem", trail.getThumbnailUrl(), thumbnailUrl)
                .add("nome do signatário", trail.getSignerName(), signerName)
                .add("cargo do signatário", trail.getSignerRole(), signerRole);

        trail.update(title, description, thumbnailUrl);
        trail.setSigner(signerName, signerRole);
        if (!changes.isEmpty()) {
            auditLog.record(AuditAction.TRAIL_UPDATED, trailId, title, changes.toString());
        }
        return TrailAdminDetailResponse.from(trail);
    }

    @Transactional
    public TrailAdminDetailResponse setPublished(UUID trailId, boolean published) {
        Trail trail = findTrail(trailId);
        if (published && trail.getCourses().stream().noneMatch(tc -> tc.getCourse().isPublished())) {
            throw ApiException.badRequest("Para publicar, a trilha precisa de pelo menos um curso publicado.");
        }
        if (trail.isPublished() != published) {
            auditLog.record(published ? AuditAction.TRAIL_PUBLISHED : AuditAction.TRAIL_UNPUBLISHED,
                    trailId, trail.getTitle(), null);
        }
        trail.setPublished(published);
        return TrailAdminDetailResponse.from(trail);
    }

    @Transactional
    public void delete(UUID trailId) {
        Trail trail = findTrail(trailId);
        if (trail.isPublished()) {
            throw ApiException.badRequest("Despublique a trilha antes de excluí-la.");
        }
        trailRepository.delete(trail);
        trailRepository.flush();
        auditLog.record(AuditAction.TRAIL_DELETED, trailId, trail.getTitle(), null);
    }

    /**
     * Substitui os cursos da trilha pela lista informada (na ordem).
     * Atualiza por diferença: remove os que saíram, reordena os que ficaram, insere os novos.
     */
    @Transactional
    public TrailAdminDetailResponse setCourses(UUID trailId, List<UUID> courseIds) {
        Trail trail = findTrail(trailId);
        if (new HashSet<>(courseIds).size() != courseIds.size()) {
            throw ApiException.badRequest("Um curso não pode aparecer duas vezes na mesma trilha.");
        }

        List<TrailCourse> current = trailCourseRepository.findByTrail_IdOrderByOrderIndexAsc(trailId);
        Map<UUID, TrailCourse> byCourseId = current.stream()
                .collect(Collectors.toMap(tc -> tc.getCourse().getId(), Function.identity()));
        List<UUID> previousIds = current.stream().map(tc -> tc.getCourse().getId()).toList();
        List<String> titles = new ArrayList<>();

        for (TrailCourse trailCourse : current) {
            if (!courseIds.contains(trailCourse.getCourse().getId())) {
                trailCourseRepository.delete(trailCourse);
            }
        }

        for (int index = 0; index < courseIds.size(); index++) {
            UUID courseId = courseIds.get(index);
            TrailCourse existing = byCourseId.get(courseId);
            if (existing != null) {
                existing.setOrderIndex(index);
                titles.add(existing.getCourse().getTitle());
            } else {
                Course course = courseRepository.findById(courseId)
                        .orElseThrow(() -> ApiException.badRequest("Curso não encontrado. Recarregue a página."));
                trailCourseRepository.save(new TrailCourse(trail, course, index));
                titles.add(course.getTitle());
            }
        }

        trailCourseRepository.flush();
        if (trail.isPublished() && courseIds.isEmpty()) {
            throw ApiException.badRequest("Uma trilha publicada precisa de pelo menos um curso.");
        }
        if (!previousIds.equals(courseIds)) {
            auditLog.record(AuditAction.TRAIL_COURSES_CHANGED, trailId, trail.getTitle(),
                    titles.isEmpty() ? "Nenhum curso" : "Agora: " + String.join(", ", titles));
        }
        return TrailAdminDetailResponse.from(trail);
    }

    private Trail findTrail(UUID trailId) {
        return trailRepository.findById(trailId)
                .orElseThrow(() -> ApiException.notFound("Trilha não encontrada."));
    }
}
