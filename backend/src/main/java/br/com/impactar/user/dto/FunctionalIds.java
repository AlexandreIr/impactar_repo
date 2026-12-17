package br.com.impactar.user.dto;

/** Mesmo formato aceito na importação CSV (UserImportPlanner). Vazio é permitido. */
public final class FunctionalIds {

    public static final String PATTERN = "^\\s*([0-9A-Za-z./-]+)?\\s*$";
    public static final String MESSAGE = "ID funcional inválido: use letras, números, ponto, barra ou hífen.";

    private FunctionalIds() {
    }
}
