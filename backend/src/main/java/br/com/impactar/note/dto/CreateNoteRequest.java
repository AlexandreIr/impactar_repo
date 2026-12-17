package br.com.impactar.note.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** positionSeconds = momento do vídeo; null em aula sem vídeo. */
public record CreateNoteRequest(
        @NotBlank(message = "Escreva a anotação.")
        @Size(max = 5000, message = "A anotação deve ter no máximo 5.000 caracteres.")
        String content,

        @Min(value = 0, message = "Momento do vídeo inválido.")
        @Max(value = 86_400, message = "Momento do vídeo inválido.")
        Integer positionSeconds
) {
}
