package br.com.impactar.user;

import br.com.impactar.organization.School;

/** Usuário a criar em lote (importação CSV). school e functionalId podem ser null. */
public record NewUserData(String name, String email, Role role, String functionalId, School school) {
}
