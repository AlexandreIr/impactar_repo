package br.com.impactar.prerequisite;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.course.Course;
import br.com.impactar.course.CourseAccessGuard;
import br.com.impactar.course.CourseRepository;
import br.com.impactar.prerequisite.PrerequisiteStore.Edge;
import br.com.impactar.prerequisite.dto.CourseRef;
import br.com.impactar.prerequisite.dto.PrerequisiteResponse;
import br.com.impactar.shared.ApiException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pré-requisitos entre cursos (S3-05, D2, D12, D13).
 * Valem no catálogo e nas trilhas: o progresso é por aluno e aula, não por matrícula.
 */
@Service
public class PrerequisiteService {

    private final PrerequisiteStore store;
    private final CourseRepository courseRepository;
    private final CourseAccessGuard guard;
    private final AuditLog auditLog;

    public PrerequisiteService(PrerequisiteStore store, CourseRepository courseRepository, CourseAccessGuard guard,
                               AuditLog auditLog) {
        this.store = store;
        this.courseRepository = courseRepository;
        this.guard = guard;
        this.auditLog = auditLog;
    }

    // ------------------------------------------------------------------ aluno

    /** Curso -> pré-requisitos que faltam ao aluno. Cursos liberados não aparecem no mapa. */
    @Transactional(readOnly = true)
    public Map<UUID, List<CourseRef>> missing(UUID userId, Collection<UUID> courseIds) {
        return courseIds.isEmpty() ? Map.of() : store.missing(userId, courseIds);
    }

    @Transactional(readOnly = true)
    public List<CourseRef> missing(UUID userId, UUID courseId) {
        return store.missing(userId, List.of(courseId)).getOrDefault(courseId, List.of());
    }

    /** "Conclua antes: Curso A, Curso B." */
    public static String message(List<CourseRef> missing) {
        return missing.stream().map(CourseRef::title).collect(Collectors.joining(", ", "Conclua antes: ", "."));
    }

    // ------------------------------------------------------------------ editor

    /** Cursos que podem ser exigidos: qualquer curso publicado, inclusive de outros instrutores. */
    @Transactional(readOnly = true)
    public List<CourseRef> options() {
        return courseRepository.findByPublishedTrueOrderByTitleAsc().stream()
                .map(course -> new CourseRef(course.getId(), course.getTitle()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PrerequisiteResponse> list(UUID courseId, CurrentUser user) {
        guard.course(courseId, user);
        return store.list(courseId);
    }

    /** Substitui a lista. Admin em qualquer curso; instrutor só nos próprios (D12). */
    @Transactional
    public List<PrerequisiteResponse> replace(UUID courseId, List<UUID> courseIds, CurrentUser user) {
        Course course = guard.course(courseId, user);
        Set<UUID> required = new LinkedHashSet<>(courseIds);
        if (required.contains(courseId)) {
            throw ApiException.badRequest("Um curso não pode ser pré-requisito dele mesmo.");
        }

        store.lockEdits();
        Set<UUID> current = store.list(courseId).stream().map(PrerequisiteResponse::id).collect(Collectors.toSet());
        Map<UUID, Course> found = courseRepository.findAllById(required).stream()
                .collect(Collectors.toMap(Course::getId, item -> item));
        for (UUID requiredId : required) {
            Course item = found.get(requiredId);
            // Pré-requisito já salvo e despublicado depois pode continuar na lista
            if (item == null || (!item.isPublished() && !current.contains(requiredId))) {
                throw ApiException.badRequest("Só cursos publicados podem ser pré-requisito. Recarregue a página.");
            }
        }

        List<UUID> cycle = findCycle(courseId, required, store.edges());
        if (!cycle.isEmpty()) {
            throw ApiException.conflict("Os pré-requisitos formariam um ciclo: " + path(cycle, course) + ".");
        }

        store.replace(courseId, required);
        if (!current.equals(required)) {
            auditLog.record(AuditAction.COURSE_PREREQUISITES_CHANGED, courseId, course.getTitle(), required.isEmpty()
                    ? "Nenhum pré-requisito"
                    : required.stream().map(id -> found.get(id).getTitle())
                            .collect(Collectors.joining(", ", "Agora exige: ", "")));
        }
        return store.list(courseId);
    }

    /**
     * Procura um caminho que sai de um dos cursos exigidos e volta ao próprio curso.
     * Retorna [curso, exigido, ..., curso] ou vazio. As ligações atuais do curso são ignoradas
     * porque serão substituídas.
     */
    static List<UUID> findCycle(UUID courseId, Collection<UUID> required, List<Edge> edges) {
        Map<UUID, List<UUID>> graph = new HashMap<>();
        for (Edge edge : edges) {
            if (!edge.courseId().equals(courseId)) {
                graph.computeIfAbsent(edge.courseId(), key -> new ArrayList<>()).add(edge.requiredId());
            }
        }

        Set<UUID> visited = new HashSet<>();
        Map<UUID, UUID> previous = new HashMap<>();
        Deque<UUID> queue = new ArrayDeque<>();
        for (UUID start : required) {
            if (visited.add(start)) {
                previous.put(start, courseId);
                queue.add(start);
            }
        }
        while (!queue.isEmpty()) {
            UUID node = queue.poll();
            for (UUID next : graph.getOrDefault(node, List.of())) {
                if (next.equals(courseId)) {
                    return buildPath(courseId, node, previous);
                }
                if (visited.add(next)) {
                    previous.put(next, node);
                    queue.add(next);
                }
            }
        }
        return List.of();
    }

    private static List<UUID> buildPath(UUID courseId, UUID last, Map<UUID, UUID> previous) {
        List<UUID> path = new ArrayList<>();
        path.add(courseId);
        for (UUID node = last; !node.equals(courseId); node = previous.get(node)) {
            path.add(1, node);
        }
        path.add(courseId);
        return path;
    }

    private String path(List<UUID> cycle, Course course) {
        Map<UUID, String> titles = courseRepository.findAllById(new HashSet<>(cycle)).stream()
                .collect(Collectors.toMap(Course::getId, Course::getTitle));
        return cycle.stream()
                .map(id -> id.equals(course.getId()) ? course.getTitle() : titles.getOrDefault(id, "?"))
                .collect(Collectors.joining(" → "));
    }
}
