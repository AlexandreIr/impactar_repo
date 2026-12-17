package br.com.impactar.learning.dto;

import java.time.LocalDate;

import br.com.impactar.trail.assignment.AssignmentStatus;

/** Trilha obrigatória do aluno (S3-01). dueDate null = sem prazo. */
public record TrailAssignmentInfo(LocalDate dueDate, AssignmentStatus status) {
}
