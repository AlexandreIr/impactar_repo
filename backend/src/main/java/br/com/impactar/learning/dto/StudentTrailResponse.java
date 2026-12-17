package br.com.impactar.learning.dto;

import java.util.List;
import java.util.UUID;

import br.com.impactar.learning.ProgressInfo;

/** assignment = null se a trilha não for obrigatória para o aluno. */
public record StudentTrailResponse(
        UUID id,
        String title,
        String description,
        String thumbnailUrl,
        int workloadHours,
        boolean enrolled,
        ProgressInfo progress,
        TrailAssignmentInfo assignment,
        List<CourseCardResponse> courses
) {
}
