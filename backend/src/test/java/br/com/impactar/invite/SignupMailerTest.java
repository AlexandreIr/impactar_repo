package br.com.impactar.invite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.notification.EmailCancelledException;
import br.com.impactar.notification.EmailKind;
import br.com.impactar.notification.EmailOutbox;
import br.com.impactar.notification.EmailService;
import br.com.impactar.notification.OutgoingEmail;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

class SignupMailerTest {

    private static final Instant CREATED = Instant.parse("2027-01-13T12:00:00Z");
    private static final Instant SENT = CREATED.plus(Duration.ofHours(2));

    private final SignupRequestRepository repository = mock(SignupRequestRepository.class);
    private final InviteLinkRepository inviteRepository = mock(InviteLinkRepository.class);
    private final SignupMailer mailer = new SignupMailer(mock(EmailService.class), repository, inviteRepository,
            mock(PlatformTransactionManager.class), Clock.fixed(SENT, ZoneOffset.UTC), "https://impactar.com.br/");

    private final UUID inviteId = UUID.randomUUID();
    private final UUID requestId = UUID.randomUUID();
    private final InviteLink invite = new InviteLink("h", "Convite", null, null, null, null, null, CREATED);
    private final SignupRequest request = new SignupRequest(inviteId, "Ana <b>", "ana@sp.gov.br", null, null, "bcrypt",
            "descartavel", CREATED, CREATED.plus(Duration.ofHours(24)));
    private final EmailOutbox email = EmailOutbox.generated(
            EmailKind.SIGNUP_CONFIRMATION, "ana@sp.gov.br", "Confirme", requestId, CREATED);

    @BeforeEach
    void setUp() {
        when(inviteRepository.findById(inviteId)).thenReturn(Optional.of(invite));
        when(repository.findById(requestId)).thenReturn(Optional.of(request));
    }

    @Test
    void linkIsGeneratedWhenSendingAndLastsTwentyFourHoursFromThen() {
        OutgoingEmail outgoing = mailer.build(email);

        String marker = "https://impactar.com.br/convite/confirmar?token=";
        int start = outgoing.text().indexOf(marker) + marker.length();
        String token = outgoing.text().substring(start, start + 43);
        assertEquals(ResetTokens.hash(token), request.getTokenHash());
        assertEquals(SENT.plus(Duration.ofHours(24)), request.getExpiresAt());
        assertTrue(outgoing.html().contains(token));
        assertTrue(outgoing.html().contains("Ana &lt;b&gt;"));
        assertFalse(outgoing.html().contains("Ana <b>"));
    }

    @Test
    void cancelledWhenTheRequestIsGoneOrTheInviteWasRevoked() {
        invite.revoke(SENT);
        assertThrows(EmailCancelledException.class, () -> mailer.build(email));

        when(repository.findById(requestId)).thenReturn(Optional.empty());
        assertThrows(EmailCancelledException.class, () -> mailer.build(email));
    }
}
