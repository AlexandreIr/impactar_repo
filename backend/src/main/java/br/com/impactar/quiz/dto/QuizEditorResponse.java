package br.com.impactar.quiz.dto;

import java.util.List;
import java.util.UUID;

/** Para quem edita o curso: inclui o gabarito. */
public record QuizEditorResponse(boolean active, int passingScore, List<Question> questions) {

    public record Question(UUID id, String statement, List<Option> options) {
    }

    public record Option(UUID id, String text, boolean correct) {
    }
}
