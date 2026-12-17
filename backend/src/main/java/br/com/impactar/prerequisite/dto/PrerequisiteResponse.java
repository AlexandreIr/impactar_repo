package br.com.impactar.prerequisite.dto;

import java.util.UUID;

/** Pré-requisito no formulário do curso. published = false: não é cobrado enquanto estiver despublicado. */
public record PrerequisiteResponse(UUID id, String title, boolean published) {
}
