package br.com.impactar.learning;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import br.com.impactar.course.Course;
import br.com.impactar.course.Lesson;

/** Regras de "continuar de onde parou" dentro de um curso. */
public final class ResumeResolver {

    private ResumeResolver() {
    }

    /** Aulas do curso na ordem de exibição (módulos e aulas já ordenados por @OrderBy). */
    public static List<Lesson> orderedLessons(Course course) {
        return course.getModules().stream()
                .flatMap(module -> module.getLessons().stream())
                .toList();
    }

    /**
     * 1. Última aula vista, no ponto em que o vídeo parou, concluída ou não (primeira vez ou revisão).
     *    Se ela já foi concluída, vem junto a próxima aula pendente.
     * 2. Sem nenhuma aula vista: a primeira aula do curso.
     */
    public static Optional<ResumePoint> resolve(List<Lesson> orderedLessons, Map<UUID, LessonProgress> progressByLesson) {
        if (orderedLessons.isEmpty()) {
            return Optional.empty();
        }

        Optional<Integer> lastSeen = IntStream.range(0, orderedLessons.size()).boxed()
                .filter(index -> {
                    LessonProgress progress = progressByLesson.get(orderedLessons.get(index).getId());
                    return progress != null && progress.wasSeen();
                })
                .max(Comparator.comparing(index ->
                        progressByLesson.get(orderedLessons.get(index).getId()).getUpdatedAt()));
        if (lastSeen.isEmpty()) {
            return Optional.of(ResumePoint.notStarted(orderedLessons.getFirst()));
        }

        Lesson lesson = orderedLessons.get(lastSeen.get());
        LessonProgress progress = progressByLesson.get(lesson.getId());
        Lesson next = progress.isCompleted() ? nextPending(orderedLessons, lastSeen.get(), progressByLesson) : null;
        return Optional.of(ResumePoint.lastSeen(lesson, progress, next));
    }

    /** Primeira pendente depois da aula; se não houver, a primeira pendente que ficou para trás. */
    private static Lesson nextPending(List<Lesson> orderedLessons, int index, Map<UUID, LessonProgress> progressByLesson) {
        return Stream.concat(
                        orderedLessons.subList(index + 1, orderedLessons.size()).stream(),
                        orderedLessons.subList(0, index).stream())
                .filter(lesson -> {
                    LessonProgress progress = progressByLesson.get(lesson.getId());
                    return progress == null || !progress.isCompleted();
                })
                .findFirst()
                .orElse(null);
    }
}
