package br.com.impactar.invite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class InviteLinkTest {

    private static final Instant NOW = Instant.parse("2027-01-13T12:00:00Z");

    private static InviteLink invite(Integer maxUses, Instant expiresAt, String domain) {
        return new InviteLink("hash", "Convite", null, domain, maxUses, expiresAt, null, NOW);
    }

    @Test
    void permanentInviteIsActiveUntilRevoked() {
        InviteLink invite = invite(null, null, null);
        assertEquals(InviteStatus.ATIVO, invite.status(NOW.plus(Duration.ofDays(3650))));

        invite.revoke(NOW);
        invite.revoke(NOW.plusSeconds(60));

        assertEquals(InviteStatus.REVOGADO, invite.status(NOW));
        assertEquals(NOW, invite.getRevokedAt());
    }

    @Test
    void expiresAtTheExactInstant() {
        InviteLink invite = invite(null, NOW, null);
        assertTrue(invite.isUsable(NOW.minusMillis(1)));
        assertEquals(InviteStatus.EXPIRADO, invite.status(NOW));
    }

    @Test
    void exhaustedWhenTheLimitIsReached() {
        InviteLink invite = invite(2, null, null);
        ReflectionTestUtils.setField(invite, "usedCount", 1);
        assertTrue(invite.isUsable(NOW));
        ReflectionTestUtils.setField(invite, "usedCount", 2);
        assertEquals(InviteStatus.ESGOTADO, invite.status(NOW));
    }

    @Test
    void domainMustMatchExactly() {
        InviteLink invite = invite(null, null, "educacao.sp.gov.br");
        assertTrue(invite.acceptsEmail("ana@educacao.sp.gov.br"));
        assertFalse(invite.acceptsEmail("ana@x.educacao.sp.gov.br"));
        assertFalse(invite.acceptsEmail("ana@falsoeducacao.sp.gov.br"));
        assertTrue(invite(null, null, null).acceptsEmail("ana@gmail.com"));
    }
}
