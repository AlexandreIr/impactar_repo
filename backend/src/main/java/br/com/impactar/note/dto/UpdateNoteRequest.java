package br.com.impactar.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateNoteRequest(
        @NotBlank(message = "Escreva a anotação.")
        @Size(max = 5000, message = "A anotação deve ter no máximo 5.000 caracteres.")
        String content
) {
}
