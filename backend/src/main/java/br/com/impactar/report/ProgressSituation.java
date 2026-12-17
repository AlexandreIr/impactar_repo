package br.com.impactar.report;

/**
 * Situação do aluno na trilha, sem sobreposição: cada matrícula conta em uma só.
 * Atrasada vence "não iniciada" e "em andamento". Calculada em SQL no ReportStore.
 */
public enum ProgressSituation {
    NAO_INICIADA("Não iniciada"),
    EM_ANDAMENTO("Em andamento"),
    ATRASADA("Atrasada"),
    CONCLUIDA("Concluída");

    private final String label;

    ProgressSituation(String label) {
        this.label = label;
    }

    /** Texto da coluna "situacao" do CSV. */
    public String label() {
        return label;
    }
}
