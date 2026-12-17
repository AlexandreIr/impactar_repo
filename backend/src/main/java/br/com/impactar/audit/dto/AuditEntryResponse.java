package br.com.impactar.audit.dto;

import java.time.Instant;

import br.com.impactar.user.Role;

/**
 * actorName e targetUserName null = usuário excluído (hasTargetUser diz se havia um).
 * Nomes atuais: não são guardados no log.
 */
public record AuditEntryResponse(
        long id,
        Instant createdAt,
        String actorName,
        Role actorRole,
        String action,
        String targetLabel,
        boolean hasTargetUser,
        String targetUserName,
        String details
) {
}
