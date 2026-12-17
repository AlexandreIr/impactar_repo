package br.com.impactar.learning.dto;

import java.util.List;
import java.util.UUID;

import br.com.impactar.learning.ProgressInfo;
import br.com.impactar.learning.ResumePoint;
import br.com.impactar.prerequisite.dto.CourseRef;
import br.com.impactar.quiz.dto.QuizStatus;

/** Página do curso para o aluno: dados, progresso, ponto de retomada (null = curso sem aulas) e sumário. */
public record StudentCourseResponse(
        UUID id,
        String title,
        String description,
        String thumbnailUrl,
        Integer workloadHours,
        String instructorName,
        boolean enrolled,
        ProgressInfo progress,
        ResumePoint resume,
        List<OutlineModule> modules,
        boolean locked,
        List<CourseRef> missingPrerequisites,
        /** null = curso sem avaliação ativa. */
        QuizStatus quiz
) {

    public record OutlineModule(UUID id, String title, List<OutlineLesson> lessons) {
    }

    public record OutlineLesson(UUID id, String title, boolean hasVideo, boolean completed) {
    }
}
