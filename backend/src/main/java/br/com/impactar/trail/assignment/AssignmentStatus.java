package br.com.impactar.trail.assignment;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Situação da trilha atribuída. A mesma regra está na consulta do TrailAssignmentStore. */
public enum AssignmentStatus {
    EM_DIA,
    ATRASADA,
    CONCLUIDA;

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /** O prazo vale até o fim do dia: só atrasa no dia seguinte. */
    public static AssignmentStatus of(boolean completed, LocalDate dueDate, LocalDate today) {
        if (completed) {
            return CONCLUIDA;
        }
        return dueDate != null && today.isAfter(dueDate) ? ATRASADA : EM_DIA;
    }

    /** Data de hoje em São Paulo (o servidor roda em UTC). */
    public static LocalDate today(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), ZONE);
    }
}
