package br.com.impactar.invite.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmSignupRequest(
        @NotBlank(message = "Link inválido ou expirado.")
        @Size(max = 100, message = "Link inválido ou expirado.")
        String token
) {
}
