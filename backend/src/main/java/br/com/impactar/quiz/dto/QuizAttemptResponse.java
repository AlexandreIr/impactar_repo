package br.com.impactar.quiz.dto;

import java.util.List;
import java.util.UUID;

/** Mostra quais questões errou, sem dizer a alternativa certa (as tentativas são ilimitadas). */
public record QuizAttemptResponse(
        int score,
        int correctAnswers,
        int totalQuestions,
        int passingScore,
        boolean passed,
        List<UUID> wrongQuestionIds,
        boolean certificateIssued
) {
}
