package br.com.impactar.user.dto;

import java.util.UUID;

import br.com.impactar.user.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * E-mail não é editável: é o login do usuário.
 * functionalId e schoolId vazios/null removem o valor atual (o formulário sempre envia os dois).
 */
public record UpdateUserRequest(
        @NotBlank(message = "Informe o nome.")
        @Size(min = 3, max = 150, message = "O nome deve ter entre 3 e 150 caracteres.")
        String name,

        @NotNull(message = "Informe o perfil.")
        Role role,

        @NotNull(message = "Informe o status.")
        Boolean active,

        @Size(max = 30, message = "ID funcional com mais de 30 caracteres.")
        @Pattern(regexp = FunctionalIds.PATTERN, message = FunctionalIds.MESSAGE)
        String functionalId,

        UUID schoolId
) {
}
