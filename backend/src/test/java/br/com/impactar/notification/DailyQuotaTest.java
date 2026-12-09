package br.com.impactar.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DailyQuotaTest {

    /** Brevo free: 300/dia, 50 reservados ao reset, massa até 200. */
    private final DailyQuota quota = new DailyQuota(300, 50, 200);

    @Test
    void emptyDayAllowsEachBandUpToItsCap() {
        assertEquals(300, quota.allowance(EmailBand.HIGH, 0, 0));
        assertEquals(250, quota.allowance(EmailBand.NORMAL, 0, 0));
        assertEquals(200, quota.allowance(EmailBand.BULK, 0, 0));
    }

    @Test
    void bulkStopsAtItsOwnCapLeavingRoomForCertificatesAndResets() {
        assertEquals(0, quota.allowance(EmailBand.BULK, 200, 200));
        assertEquals(50, quota.allowance(EmailBand.NORMAL, 200, 200));
        assertEquals(100, quota.allowance(EmailBand.HIGH, 200, 200));
    }

    @Test
    void generalQuotaExhaustedStillLetsPasswordResetThrough() {
        assertEquals(0, quota.allowance(EmailBand.NORMAL, 250, 200));
        assertEquals(0, quota.allowance(EmailBand.BULK, 250, 150));
        assertEquals(50, quota.allowance(EmailBand.HIGH, 250, 200));
    }

    @Test
    void nothingLeavesAfterDailyLimit() {
        for (EmailBand band : EmailBand.values()) {
            assertEquals(0, quota.allowance(band, 300, 200));
            assertEquals(0, quota.allowance(band, 320, 200), "nunca negativo");
        }
    }

    @Test
    void rejectsReserveLargerThanLimit() {
        assertThrows(IllegalArgumentException.class, () -> new DailyQuota(300, 301, 200));
    }
}
