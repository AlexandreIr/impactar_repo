package br.com.impactar.invite.dto;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param directorateId      null = convite geral
 * @param validUntil         último dia de validade (fuso de São Paulo); null = permanente
 * @param maxUses            null = sem limite
 * @param allowedEmailDomain opcional, com ou sem "@"
 */
public record CreateInviteRequest(
        @NotBlank(message = "Informe o nome do convite.")
        @Size(max = 150, message = "O nome deve ter no máximo 150 caracteres.")
        String label,

        UUID directorateId,

        LocalDate validUntil,

        @Min(value = 1, message = "O limite deve ser de pelo menos 1 uso.")
        @Max(value = 100_000, message = "O limite deve ser de no máximo 100.000 usos.")
        Integer maxUses,

        @Size(max = 100, message = "Domínio com mais de 100 caracteres.")
        @Pattern(regexp = "^\\s*$|^\\s*@?[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+\\s*$",
                message = "Domínio inválido. Exemplo: professor.educacao.sp.gov.br")
        String allowedEmailDomain
) {
}
