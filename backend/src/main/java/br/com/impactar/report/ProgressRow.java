package br.com.impactar.report;

import java.time.Instant;
import java.time.LocalDate;

/** Linha da exportação: um aluno em uma trilha. */
public record ProgressRow(
        String name,
        String email,
        String functionalId,
        String directorateName,
        String schoolName,
        String trailTitle,
        boolean mandatory,
        LocalDate dueDate,
        int percent,
        ProgressSituation situation,
        Instant completedAt,
        Instant lastLoginAt
) {
}
