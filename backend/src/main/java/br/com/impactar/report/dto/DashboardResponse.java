package br.com.impactar.report.dto;

import java.util.List;
import java.util.UUID;

/** Números do painel. Só alunos com conta ativa e trilhas publicadas, como na exportação. */
public record DashboardResponse(UserStats users, List<TrailStats> trails, CertificateStats certificates) {

    /**
     * @param loggedInLast30Days fizeram login nos últimos 30 dias
     * @param neverLoggedIn      nunca entraram
     * @param welcomeQueued      e-mail de boas-vindas ainda na fila
     */
    public record UserStats(long total, long loggedInLast30Days, long neverLoggedIn, long welcomeQueued) {
    }

    /** enrolled = notStarted + inProgress + late + completed. assigned = quantos receberam do admin. */
    public record TrailStats(UUID id, String title, long enrolled, long assigned,
                             long notStarted, long inProgress, long late, long completed) {
    }

    /** Emitidos no período escolhido. */
    public record CertificateStats(long courses, long trails) {
    }
}
