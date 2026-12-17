package br.com.impactar.prerequisite.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Lista completa dos cursos exigidos (substitui a atual). Vazia = sem pré-requisitos. */
public record PrerequisitesRequest(
        @NotNull(message = "Informe os pré-requisitos.")
        @Size(max = 20, message = "Um curso pode ter no máximo 20 pré-requisitos.")
        List<@NotNull(message = "Curso inválido.") UUID> courseIds
) {
}
