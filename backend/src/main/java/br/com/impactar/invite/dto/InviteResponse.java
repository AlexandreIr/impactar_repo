package br.com.impactar.invite.dto;

import java.time.Instant;
import java.util.UUID;

import br.com.impactar.invite.InviteLink;
import br.com.impactar.invite.InviteStatus;

/** Convite na lista do admin. O link não volta a aparecer (D10). */
public record InviteResponse(
        UUID id,
        String label,
        String directorateName,
        String allowedEmailDomain,
        Integer maxUses,
        int usedCount,
        Instant expiresAt,
        Instant createdAt,
        InviteStatus status
) {

    public static InviteResponse from(InviteLink invite, Instant now) {
        return new InviteResponse(
                invite.getId(),
                invite.getLabel(),
                invite.getDirectorate() == null ? null : invite.getDirectorate().getName(),
                invite.getAllowedEmailDomain(),
                invite.getMaxUses(),
                invite.getUsedCount(),
                invite.getExpiresAt(),
                invite.getCreatedAt(),
                invite.status(now));
    }
}
