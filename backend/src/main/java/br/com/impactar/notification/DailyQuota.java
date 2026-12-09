package br.com.impactar.notification;

/**
 * Cota diária do provedor (Brevo free ≈ 300/dia), dividida por faixa:
 *
 * - HIGH:   até dailyLimit (inclui a reserva).
 * - NORMAL: até dailyLimit - reservedHighPriority.
 * - BULK:   como NORMAL, e no máximo bulkDailyLimit e-mails de massa no dia.
 *
 * usedTotal e usedBulk contam SENT de hoje + SENDING.
 */
public record DailyQuota(int dailyLimit, int reservedHighPriority, int bulkDailyLimit) {

    public DailyQuota {
        if (dailyLimit < 1 || reservedHighPriority < 0 || reservedHighPriority > dailyLimit || bulkDailyLimit < 0) {
            throw new IllegalArgumentException("Cota de e-mail inválida");
        }
    }

    /** Quantos e-mails da faixa ainda podem sair hoje. */
    public int allowance(EmailBand band, long usedTotal, long usedBulk) {
        long general = (long) dailyLimit - reservedHighPriority - usedTotal;
        long allowed = switch (band) {
            case HIGH -> dailyLimit - usedTotal;
            case NORMAL -> general;
            case BULK -> Math.min(general, bulkDailyLimit - usedBulk);
        };
        return (int) Math.max(0, allowed);
    }
}
