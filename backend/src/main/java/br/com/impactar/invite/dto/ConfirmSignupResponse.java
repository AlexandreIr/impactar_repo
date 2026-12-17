package br.com.impactar.invite.dto;

/** functionalIdIgnored = o ID funcional informado já era de outro usuário e não foi gravado. */
public record ConfirmSignupResponse(boolean functionalIdIgnored) {
}
