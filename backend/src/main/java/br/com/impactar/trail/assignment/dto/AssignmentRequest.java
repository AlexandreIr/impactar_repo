package br.com.impactar.trail.assignment.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import br.com.impactar.trail.assignment.AssignmentTarget;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** ids = diretorias, escolas ou usuários, conforme o target. dueDate é opcional e exige mandatory. */
public record AssignmentRequest(
        @NotNull(message = "Escolha o público da atribuição.")
        AssignmentTarget target,

        @NotEmpty(message = "Selecione pelo menos um item.")
        @Size(max = 2000, message = "Selecione no máximo 2.000 itens.")
        List<@NotNull(message = "Item inválido.") UUID> ids,

        @NotNull(message = "Informe se a trilha é obrigatória.")
        Boolean mandatory,

        LocalDate dueDate
) {
}
