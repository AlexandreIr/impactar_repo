package br.com.impactar.invite.dto;

import br.com.impactar.invite.InviteLink;

/** O que a página de cadastro precisa saber. O nome interno do convite não é exposto. */
public record PublicInviteResponse(String directorateName, String allowedEmailDomain) {

    public static PublicInviteResponse from(InviteLink invite) {
        return new PublicInviteResponse(
                invite.getDirectorate() == null ? null : invite.getDirectorate().getName(),
                invite.getAllowedEmailDomain());
    }
}
