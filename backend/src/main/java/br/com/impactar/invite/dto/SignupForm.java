package br.com.impactar.invite.dto;

import java.util.UUID;

import br.com.impactar.user.dto.FunctionalIds;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Cadastro pelo convite. Não há campo de perfil: a conta é sempre ALUNO. */
public record SignupForm(
        @NotBlank(message = "Informe o nome.")
        @Size(min = 3, max = 150, message = "O nome deve ter entre 3 e 150 caracteres.")
        String name,

        @NotBlank(message = "Informe o e-mail.")
        @Email(message = "E-mail inválido.")
        @Size(max = 255, message = "E-mail muito longo.")
        String email,

        @Size(max = 30, message = "ID funcional com mais de 30 caracteres.")
        @Pattern(regexp = FunctionalIds.PATTERN, message = FunctionalIds.MESSAGE)
        String functionalId,

        @NotNull(message = "Selecione a escola.")
        UUID schoolId,

        @NotBlank(message = "Informe a senha.")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres.")
        String password
) {
}
