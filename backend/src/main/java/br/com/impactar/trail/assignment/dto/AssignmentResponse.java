package br.com.impactar.trail.assignment.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import br.com.impactar.trail.assignment.AssignmentStatus;

/** Linha da aba "Atribuições". schoolName e directorateName podem ser null. */
public record AssignmentResponse(
        UUID userId,
        String name,
        String email,
        String schoolName,
        String directorateName,
        boolean mandatory,
        LocalDate dueDate,
        Instant assignedAt,
        int percent,
        AssignmentStatus status
) {
}
