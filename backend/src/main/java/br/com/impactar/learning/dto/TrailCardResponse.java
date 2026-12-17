package br.com.impactar.learning.dto;

import java.util.UUID;

import br.com.impactar.learning.ProgressInfo;

/** assignment = null se a trilha não for obrigatória para o aluno. */
public record TrailCardResponse(
        UUID id,
        String title,
        String description,
        String thumbnailUrl,
        int courseCount,
        int workloadHours,
        boolean enrolled,
        ProgressInfo progress,
        TrailAssignmentInfo assignment
) {
}
