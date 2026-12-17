package br.com.impactar.trail.assignment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class AssignmentStatusTest {

    private static final LocalDate DUE = LocalDate.of(2027, 2, 28);

    private static LocalDate todayAt(String instant) {
        return AssignmentStatus.today(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    @Test
    void dueDateIsValidUntilTheEndOfTheDayInSaoPaulo() {
        // 1º/03 às 02:59 em UTC ainda é 28/02 às 23:59 em São Paulo
        assertEquals(AssignmentStatus.EM_DIA, AssignmentStatus.of(false, DUE, todayAt("2027-03-01T02:59:00Z")));
        assertEquals(AssignmentStatus.ATRASADA, AssignmentStatus.of(false, DUE, todayAt("2027-03-01T03:00:00Z")));
    }

    @Test
    void completedTrailIsNeverLate() {
        assertEquals(AssignmentStatus.CONCLUIDA, AssignmentStatus.of(true, DUE, DUE.plusDays(30)));
    }

    @Test
    void withoutDueDateItIsAlwaysOnTime() {
        assertEquals(AssignmentStatus.EM_DIA, AssignmentStatus.of(false, null, DUE));
    }
}
