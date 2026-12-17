package br.com.impactar.invite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.CurrentUser;
import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.invite.dto.CreateInviteRequest;
import br.com.impactar.invite.dto.CreatedInviteResponse;
import br.com.impactar.organization.RegionalDirectorate;
import br.com.impactar.organization.RegionalDirectorateRepository;
import br.com.impactar.organization.SchoolRef;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class InviteServiceTest {

    /** 14/01/2027 às 01:00 em UTC = 13/01/2027 às 22:00 em São Paulo. */
    private static final Instant NOW = Instant.parse("2027-01-14T01:00:00Z");

    private final InviteLinkRepository repository = mock(InviteLinkRepository.class);
    private final RegionalDirectorateRepository directorateRepository = mock(RegionalDirectorateRepository.class);
    private final SchoolRepository schoolRepository = mock(SchoolRepository.class);
    private final InviteService service = new InviteService(repository, directorateRepository, schoolRepository,
            Clock.fixed(NOW, ZoneOffset.UTC), mock(AuditLog.class), "https://impactar.com.br/");
    private final CurrentUser admin = new CurrentUser(UUID.randomUUID(), Role.ADMIN);

    @BeforeEach
    void setUp() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private InviteLink saved() {
        ArgumentCaptor<InviteLink> captor = ArgumentCaptor.forClass(InviteLink.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void linkAppearsOnceAndOnlyTheHashIsStored() {
        CreatedInviteResponse created = service.create(
                new CreateInviteRequest(" DE Norte 1 ", null, null, null, " @Educacao.SP.gov.br "), admin);

        InviteLink invite = saved();
        String token = created.link().substring("https://impactar.com.br/convite/".length());
        assertTrue(created.link().startsWith("https://impactar.com.br/convite/"));
        assertEquals(43, token.length());
        assertNotEquals(token, invite.getTokenHash());
        assertEquals(ResetTokens.hash(token), invite.getTokenHash());
        assertEquals("DE Norte 1", invite.getLabel());
        assertEquals("educacao.sp.gov.br", invite.getAllowedEmailDomain());
        assertNull(invite.getExpiresAt());
        assertNull(invite.getMaxUses());
    }

    @Test
    void validUntilLastsTheWholeDayInSaoPaulo() {
        service.create(new CreateInviteRequest("Hoje", null, LocalDate.of(2027, 1, 13), null, null), admin);

        assertEquals(Instant.parse("2027-01-14T03:00:00Z"), saved().getExpiresAt());
    }

    @Test
    void pastDateAndUnknownDirectorateAreRejected() {
        assertThrows(ApiException.class, () -> service.create(
                new CreateInviteRequest("Ontem", null, LocalDate.of(2027, 1, 12), null, null), admin));
        when(directorateRepository.findById(any())).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> service.create(
                new CreateInviteRequest("DE", UUID.randomUUID(), null, null, null), admin));
        verify(repository, never()).save(any());
    }

    @Test
    void everyUnusableInviteGivesTheSameError() {
        InviteLink revoked = new InviteLink("h", "R", null, null, null, null, null, NOW);
        revoked.revoke(NOW);
        when(repository.findByTokenHash(ResetTokens.hash("revogado"))).thenReturn(Optional.of(revoked));
        when(repository.findByTokenHash(ResetTokens.hash("expirado"))).thenReturn(Optional.of(
                new InviteLink("h", "E", null, null, null, NOW.minusSeconds(1), null, NOW)));

        for (String token : List.of("revogado", "expirado", "inventado", " ", "x".repeat(500))) {
            ApiException ex = assertThrows(ApiException.class, () -> service.findUsable(token));
            assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
            assertEquals(InviteService.INVALID_INVITE, ex.getMessage());
        }
    }

    @Test
    void directorateInviteSearchesOnlyItsSchools() {
        RegionalDirectorate directorate = new RegionalDirectorate("Norte 1");
        ReflectionTestUtils.setField(directorate, "id", UUID.randomUUID());
        when(repository.findByTokenHash(ResetTokens.hash("de"))).thenReturn(Optional.of(
                new InviteLink("h", "DE", directorate, null, null, null, null, NOW)));
        List<SchoolRef> schools = List.of(new SchoolRef(UUID.randomUUID(), "Norte 1", "EE A"));
        when(schoolRepository.searchRefsInDirectorate(eq(directorate.getId()), eq("ee"), any())).thenReturn(schools);

        assertEquals(schools, service.searchSchools("de", " EE "));
        assertEquals(List.of(), service.searchSchools("de", "e"));
        verify(schoolRepository, never()).searchRefs(any(), any());
    }
}
