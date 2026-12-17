package br.com.impactar.quiz.dto;

import java.util.List;
import java.util.UUID;

/** Para o aluno: nunca inclui o gabarito. bestScore null = ainda não fez. */
public record StudentQuizResponse(
        UUID courseId,
        String courseTitle,
        int passingScore,
        boolean passed,
        Integer bestScore,
        int attempts,
        List<Question> questions
) {

    public record Question(UUID id, String statement, List<Option> options) {
    }

    public record Option(UUID id, String text) {
    }
}
