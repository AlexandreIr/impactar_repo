package br.com.impactar.notification;

/** Faixas de prioridade usadas pela cota diária. */
public enum EmailBand {

    /** Prioridade 1: pode usar a cota reservada. */
    HIGH(1, 1),
    /** Prioridades 2 a 4: cota geral. */
    NORMAL(2, 4),
    /** Prioridades 5 a 9: cota geral, com teto próprio (carga em massa). */
    BULK(5, 9);

    private final int minPriority;
    private final int maxPriority;

    EmailBand(int minPriority, int maxPriority) {
        this.minPriority = minPriority;
        this.maxPriority = maxPriority;
    }

    public int minPriority() {
        return minPriority;
    }

    public int maxPriority() {
        return maxPriority;
    }
}
