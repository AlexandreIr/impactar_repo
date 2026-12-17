package br.com.impactar.learning.dto;

import java.util.List;
import java.util.UUID;

import br.com.impactar.course.Course;
import br.com.impactar.learning.ProgressInfo;
import br.com.impactar.prerequisite.dto.CourseRef;

/**
 * completed = certificado emitido, ou 100% das aulas sem avaliação pendente, por qualquer caminho
 * (avulso ou outra trilha).
 * locked = faltam pré-requisitos (missingPrerequisites).
 */
public record CourseCardResponse(
        UUID id,
        String title,
        String description,
        String thumbnailUrl,
        Integer workloadHours,
        String instructorName,
        boolean enrolled,
        ProgressInfo progress,
        boolean completed,
        boolean locked,
        List<CourseRef> missingPrerequisites
) {

    public static CourseCardResponse from(Course course, boolean enrolled, ProgressInfo progress,
                                          boolean certified, boolean quizPending,
                                          List<CourseRef> missing) {
        ProgressInfo current = progress == null ? ProgressInfo.EMPTY : progress;
        return new CourseCardResponse(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getThumbnailUrl(),
                course.getWorkloadHours(),
                course.getInstructor().getName(),
                enrolled,
                current,
                certified || (current.isComplete() && !quizPending),
                !missing.isEmpty(),
                missing);
    }
}
