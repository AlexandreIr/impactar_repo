package br.com.impactar.learning;

import java.util.UUID;

import br.com.impactar.course.Lesson;

/**
 * Onde retomar um curso.
 *
 * @param started         false = nenhuma aula aberta ainda; a aula é a primeira do curso
 * @param lessonCompleted a aula já foi concluída (o aluno está revendo)
 * @param positionSeconds segundo em que o vídeo parou; 0 = do início
 * @param nextLessonId    próxima aula pendente, só quando a última vista já foi concluída
 */
public record ResumePoint(
        UUID lessonId,
        String lessonTitle,
        boolean started,
        boolean lessonCompleted,
        int positionSeconds,
        UUID nextLessonId,
        String nextLessonTitle
) {

    static ResumePoint notStarted(Lesson first) {
        return new ResumePoint(first.getId(), first.getTitle(), false, false, 0, null, null);
    }

    static ResumePoint lastSeen(Lesson lesson, LessonProgress progress, Lesson next) {
        return new ResumePoint(
                lesson.getId(), lesson.getTitle(), true, progress.isCompleted(), progress.getLastPositionSeconds(),
                next == null ? null : next.getId(), next == null ? null : next.getTitle());
    }
}
