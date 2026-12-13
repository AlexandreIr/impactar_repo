package br.com.impactar.consent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AcceptTermsRequest(
        @NotBlank(message = "Informe a versão do termo.")
        @Size(max = 20, message = "Versão do termo inválida.")
        String version
) {
}
