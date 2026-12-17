package br.com.impactar.quiz.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Avaliação inteira: o que vier substitui o que existia. 500 questões é só proteção contra abuso. */
public record QuizEditorRequest(
        @NotNull(message = "Informe se a avaliação está ativa.")
        Boolean active,

        @NotNull(message = "Informe a nota mínima.")
        @Min(value = 1, message = "A nota mínima deve ficar entre 1% e 100%.")
        @Max(value = 100, message = "A nota mínima deve ficar entre 1% e 100%.")
        Integer passingScore,

        @NotNull(message = "Informe as questões.")
        @Size(max = 500, message = "A avaliação deve ter no máximo 500 questões.")
        List<@NotNull(message = "Questão inválida.") @Valid Question> questions
) {

    public record Question(
            @NotBlank(message = "Escreva o enunciado de todas as questões.")
            @Size(max = 5000, message = "O enunciado deve ter no máximo 5.000 caracteres.")
            String statement,

            @NotNull(message = "Informe as alternativas.")
            @Size(min = 2, max = 10, message = "Cada questão precisa de 2 a 10 alternativas.")
            List<@NotNull(message = "Alternativa inválida.") @Valid Option> options
    ) {
    }

    public record Option(
            @NotBlank(message = "Escreva o texto de todas as alternativas.")
            @Size(max = 1000, message = "A alternativa deve ter no máximo 1.000 caracteres.")
            String text,

            boolean correct
    ) {
    }
}
