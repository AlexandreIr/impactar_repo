package br.com.impactar.invite.dto;

/** Única resposta que traz o link completo (D10). */
public record CreatedInviteResponse(InviteResponse invite, String link) {
}
