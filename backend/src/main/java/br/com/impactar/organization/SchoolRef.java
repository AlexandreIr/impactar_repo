package br.com.impactar.organization;

import java.util.UUID;

/** Escola sem entidade JPA: id, diretoria e nome (importação CSV e buscas). */
public record SchoolRef(UUID id, String directorateName, String name) {
}
