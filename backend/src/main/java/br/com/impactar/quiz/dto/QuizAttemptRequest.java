package br.com.impactar.quiz.dto;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Questão -> alternativa escolhida. */
public record QuizAttemptRequest(
        @NotNull(message = "Responda todas as questões.")
        Map<UUID, UUID> answers
) {
}
