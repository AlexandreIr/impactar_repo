package br.com.impactar.trail.assignment.dto;

/**
 * Resultado da prévia e da gravação.
 *
 * @param newEnrollments   alunos que ainda não estavam na trilha
 * @param upgraded         já matriculados por conta própria; a matrícula passa a ser obrigatória
 * @param alreadyMandatory já tinham a trilha como obrigatória; nada muda, nem o prazo
 * @param skipped          inativos e não alunos (e já matriculados, se a atribuição não for obrigatória)
 */
public record AssignmentResult(int newEnrollments, int upgraded, int alreadyMandatory, int skipped) {
}
