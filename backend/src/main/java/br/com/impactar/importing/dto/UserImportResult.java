package br.com.impactar.importing.dto;

/**
 * @param emailsQueued  e-mails de boas-vindas na fila (um por usuário novo)
 * @param estimatedDays dias para a fila esvaziar, pelo teto diário de e-mails de massa
 */
public record UserImportResult(int created, int updated, int emailsQueued, int estimatedDays) {
}
