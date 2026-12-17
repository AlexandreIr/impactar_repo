package br.com.impactar.quiz.dto;

/** Situação da avaliação ativa de um curso para um aluno. */
public record QuizStatus(int passingScore, int questionCount, Integer bestScore, int attempts, boolean passed) {
}
