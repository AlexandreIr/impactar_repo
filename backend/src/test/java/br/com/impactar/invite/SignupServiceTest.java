package br.com.impactar.invite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.invite.dto.SignupForm;
import br.com.impactar.organization.RegionalDirectorate;
import br.com.impactar.organization.School;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class SignupServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-13T12:00:00Z");
    private static final String EMAIL = "ana@educacao.sp.gov.br";

    private final InviteService inviteService = mock(InviteService.class);
    private final InviteLinkRepository inviteRepository = mock(InviteLinkRepository.class);
    private final SignupRequestRepository repository = mock(SignupRequestRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final SchoolRepository schoolRepository = mock(SchoolRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final SignupMailer mailer = mock(SignupMailer.class);
    private final SignupService service = new SignupService(inviteService, inviteRepository, repository,
            userRepository, schoolRepository, passwordEncoder, mailer, Clock.fixed(NOW, ZoneOffset.UTC));

    private final RegionalDirectorate norte = directorate("Norte 1");
    private final School school = school(norte);
    private final School otherSchool = school(directorate("Sul 2"));
    private final InviteLink invite = new InviteLink("h", "DE Norte 1", norte, "educacao.sp.gov.br", 1, null, null, NOW);

    private static RegionalDirectorate directorate(String name) {
        RegionalDirectorate directorate = new RegionalDirectorate(name);
        ReflectionTestUtils.setField(directorate, "id", UUID.randomUUID());
        return directorate;
    }

    private School school(RegionalDirectorate directorate) {
        School item = new School(directorate, "EE " + directorate.getName());
        ReflectionTestUtils.setField(item, "id", UUID.randomUUID());
        return item;
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(invite, "id", UUID.randomUUID());
        when(inviteService.findUsable("convite")).thenReturn(invite);
        when(schoolRepository.findById(school.getId())).thenReturn(Optional.of(school));
        when(schoolRepository.findById(otherSchool.getId())).thenReturn(Optional.of(otherSchool));
        when(passwordEncoder.encode("Senha@123")).thenReturn("bcrypt");
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(inviteRepository.claimUse(invite.getId(), NOW)).thenReturn(1);
    }

    private static SignupForm form(String email, UUID schoolId) {
        return new SignupForm(" Ana Souza ", email, " 123 ", schoolId, "Senha@123");
    }

    private SignupRequest pending(Instant expiresAt) {
        SignupRequest request = new SignupRequest(invite.getId(), "Ana Souza", EMAIL, "123", school.getId(), "bcrypt",
                ResetTokens.hash("link"), NOW.minusSeconds(60), expiresAt);
        when(repository.findForUpdate(ResetTokens.hash("link"))).thenReturn(Optional.of(request));
        return request;
    }

    private void assertInvalidLink(String token) {
        ApiException ex = assertThrows(ApiException.class, () -> service.confirm(token));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Link inválido ou expirado.", ex.getMessage());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void signupOnlyStoresAPendingRequest() {
        service.signup("convite", form(" Ana@Educacao.sp.gov.br ", school.getId()));

        ArgumentCaptor<SignupRequest> captor = ArgumentCaptor.forClass(SignupRequest.class);
        verify(repository).save(captor.capture());
        SignupRequest request = captor.getValue();
        assertEquals("Ana Souza", request.getName());
        assertEquals(EMAIL, request.getEmail());
        assertEquals("123", request.getFunctionalId());
        assertEquals("bcrypt", request.getPasswordHash());
        assertEquals(NOW.plus(Duration.ofHours(24)), request.getExpiresAt());
        verify(repository).deleteByEmail(EMAIL);
        verify(mailer).queueConfirmation(request);
        verify(userRepository, never()).saveAndFlush(any());
        verify(inviteRepository, never()).claimUse(any(), any());
    }

    @Test
    void existingEmailGetsTheSameAnswerAndOnlyAnEmail() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        service.signup("convite", form(EMAIL, school.getId()));

        verify(passwordEncoder).encode("Senha@123");
        verify(mailer).queueExistingAccount(EMAIL);
        verify(repository, never()).save(any());
    }

    @Test
    void otherDomainAndSchoolFromOtherDirectorateAreRejected() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.signup("convite", form("ana@gmail.com", school.getId()))).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.signup("convite", form(EMAIL, otherSchool.getId()))).getStatus());
        verify(repository, never()).save(any());
        verify(mailer, never()).queueExistingAccount(anyString());
    }

    @Test
    void confirmCreatesTheStudentWithTheChosenPassword() {
        SignupRequest request = pending(NOW.plusSeconds(1));

        assertFalse(service.confirm(" link ").functionalIdIgnored());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User user = captor.getValue();
        assertEquals(Role.STUDENT, user.getRole());
        assertEquals(EMAIL, user.getEmail());
        assertEquals("bcrypt", user.getPasswordHash());
        assertFalse(user.isMustChangePassword());
        assertEquals("123", user.getFunctionalId());
        assertSame(school, user.getSchool());
        assertEquals(invite.getId(), user.getInviteId());
        verify(repository).delete(request);
    }

    @Test
    void functionalIdOfAnotherUserIsDroppedAndReported() {
        pending(NOW.plusSeconds(1));
        when(userRepository.existsByFunctionalId("123")).thenReturn(true);

        assertTrue(service.confirm("link").functionalIdIgnored());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertNull(captor.getValue().getFunctionalId());
    }

    @Test
    void expiredOrUnknownLinkIsRejected() {
        pending(NOW);
        assertInvalidLink("link");
        assertInvalidLink("inventado");
        verify(inviteRepository, never()).claimUse(any(), any());
    }

    @Test
    void inviteRevokedExpiredOrExhaustedBeforeTheClickBlocksTheConfirmation() {
        pending(NOW.plusSeconds(1));
        when(inviteRepository.claimUse(invite.getId(), NOW)).thenReturn(0);

        assertInvalidLink("link");
    }

    @Test
    void accountCreatedMeanwhileBlocksTheConfirmation() {
        pending(NOW.plusSeconds(1));
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertInvalidLink("link");
    }

    @Test
    void renewedTokenReplacesThePreviousLink() {
        SignupRequest request = pending(NOW.plusSeconds(1));
        String before = request.getTokenHash();

        request.renewToken(ResetTokens.hash("novo"), NOW.plus(Duration.ofHours(24)));

        assertNotEquals(before, request.getTokenHash());
        assertFalse(request.isExpired(NOW.plus(Duration.ofHours(23))));
    }

    @Test
    void purgeRemovesExpiredRequests() {
        service.purgeExpired();

        verify(repository).deleteExpiredBefore(NOW);
    }
}
