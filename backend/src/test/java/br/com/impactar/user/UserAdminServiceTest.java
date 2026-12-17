package br.com.impactar.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.TemporaryPasswordGenerator;
import br.com.impactar.auth.session.RefreshTokenService;
import br.com.impactar.notification.CredentialsMailer;
import br.com.impactar.organization.RegionalDirectorate;
import br.com.impactar.organization.School;
import br.com.impactar.organization.SchoolRepository;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;
import br.com.impactar.user.UserAdminService;
import br.com.impactar.user.UserRepository;
import br.com.impactar.user.dto.CreateUserRequest;
import br.com.impactar.user.dto.UpdateUserRequest;
import br.com.impactar.user.dto.UserResponse;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class UserAdminServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final CredentialsMailer credentialsMailer = mock(CredentialsMailer.class);
    private final RefreshTokenService refreshTokenService = mock(RefreshTokenService.class);
    private final SchoolRepository schoolRepository = mock(SchoolRepository.class);
    private final AuditLog auditLog = mock(AuditLog.class);
    private final UserAdminService service = new UserAdminService(userRepository, passwordEncoder,
            new TemporaryPasswordGenerator(), credentialsMailer, refreshTokenService, schoolRepository,
            auditLog);

    @Test
    void createSavesUserWithUnusablePasswordAndQueuesWelcome() {
        when(userRepository.existsByEmail("joao@sp.gov.br")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = service.create(new CreateUserRequest(" João ", " Joao@SP.gov.br ", Role.STUDENT, null, null));

        assertEquals("João", response.name());
        assertEquals("joao@sp.gov.br", response.email());
        assertTrue(response.mustChangePassword());
        verify(credentialsMailer).queueWelcome(any(User.class));
    }

    @Test
    void createRejectsDuplicateEmailWithoutSendingEmail() {
        when(userRepository.existsByEmail("joao@sp.gov.br")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(new CreateUserRequest("João", "joao@sp.gov.br", Role.STUDENT, null, null)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(credentialsMailer, never()).queueWelcome(any());
    }

    @Test
    void resetPasswordInvalidatesCurrentPasswordAndQueuesEmail() {
        User user = new User("Ana", "ana@sp.gov.br", passwordEncoder.encode("Antiga@123"), Role.INSTRUCTOR);
        user.changePassword(passwordEncoder.encode("Definitiva@123"));
        when(userRepository.findById(any())).thenReturn(Optional.of(user));

        service.resetPassword(UUID.randomUUID());

        assertTrue(user.isMustChangePassword());
        assertFalse(passwordEncoder.matches("Definitiva@123", user.getPasswordHash()));
        verify(credentialsMailer).queueAccessReset(user);
        verify(refreshTokenService).revokeAll(user.getId());
    }

    @Test
    void resetPasswordRejectsInactiveUser() {
        User user = new User("Ana", "ana@sp.gov.br", "hash", Role.STUDENT);
        user.setActive(false);
        when(userRepository.findById(any())).thenReturn(Optional.of(user));

        assertThrows(ApiException.class, () -> service.resetPassword(UUID.randomUUID()));
        verify(credentialsMailer, never()).queueAccessReset(any());
        verify(refreshTokenService, never()).revokeAll(any());
    }

    @Test
    void updateRejectsChangeThatWouldLockAdminOut() {
        UUID adminId = UUID.randomUUID();
        User admin = new User("Admin", "admin@sp.gov.br", "hash", Role.ADMIN);
        ReflectionTestUtils.setField(admin, "id", adminId);   // id normalmente gerado pelo JPA
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        assertThrows(ApiException.class,
                () -> service.update(adminId, new UpdateUserRequest("Admin", Role.ADMIN, false, null, null), adminId));
        assertThrows(ApiException.class,
                () -> service.update(adminId, new UpdateUserRequest("Admin", Role.STUDENT, true, null, null), adminId));
        assertTrue(admin.isActive());
        assertEquals(Role.ADMIN, admin.getRole());
    }

    @Test
    void deactivationRevokesAllSessions() {
        UUID userId = UUID.randomUUID();
        User user = new User("Ana", "ana@sp.gov.br", "hash", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        service.update(userId, new UpdateUserRequest("Ana", Role.STUDENT, false, null, null), UUID.randomUUID());

        assertFalse(user.isActive());
        verify(refreshTokenService).revokeAll(userId);
    }

    @Test
    void updateWithoutDeactivationKeepsSessions() {
        UUID userId = UUID.randomUUID();
        User user = new User("Ana", "ana@sp.gov.br", "hash", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        service.update(userId, new UpdateUserRequest("Ana Souza", Role.INSTRUCTOR, true, null, null), UUID.randomUUID());
        verify(auditLog).recordUser(AuditAction.USER_UPDATED, user.getId(),
                "Alterou: nome, perfil (Aluno → Instrutor)");

        verify(refreshTokenService, never()).revokeAll(any());
    }

    @Test
    void createImportedSharesOneUnusableHashAndQueuesWelcomeForEach() {
        when(userRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<User> created = service.createImported(List.of(
                new NewUserData("Ana Souza", "ana@sp.gov.br", Role.STUDENT, "111", null),
                new NewUserData("Bia Lima", "bia@sp.gov.br", Role.INSTRUCTOR, null, null)));

        assertEquals(2, created.size());
        assertEquals("111", created.get(0).getFunctionalId());
        assertTrue(created.get(0).isMustChangePassword());
        assertEquals(created.get(0).getPasswordHash(), created.get(1).getPasswordHash());
        verify(credentialsMailer, times(2)).queueWelcomeForNewUser(any(User.class));
        verify(credentialsMailer, never()).queueWelcome(any());
    }

    @Test
    void createImportedWithNothingToCreateDoesNothing() {
        assertTrue(service.createImported(List.of()).isEmpty());
        verify(userRepository, never()).saveAll(anyList());
    }

    @Test
    void createRejectsFunctionalIdOfAnotherUser() {
        when(userRepository.existsByFunctionalId("111")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(new CreateUserRequest("João", "joao@sp.gov.br", Role.STUDENT, " 111 ", null)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void createWithFunctionalIdAndSchool() {
        UUID schoolId = UUID.randomUUID();
        School school = new School(new RegionalDirectorate("Norte 1"), "EE A");
        when(schoolRepository.findById(schoolId)).thenReturn(Optional.of(school));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(new CreateUserRequest("João", "joao@sp.gov.br", Role.STUDENT, " 111 ", schoolId));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertEquals("111", saved.getValue().getFunctionalId());
        assertEquals(school, saved.getValue().getSchool());
    }

    @Test
    void unknownSchoolIsBadRequest() {
        UUID schoolId = UUID.randomUUID();
        when(schoolRepository.findById(schoolId)).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> service.create(new CreateUserRequest("João", "joao@sp.gov.br", Role.STUDENT, null, schoolId)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void updateKeepsOwnFunctionalIdAndClearsSchool() {
        UUID userId = UUID.randomUUID();
        User user = new User("Ana", "ana@sp.gov.br", "hash", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", userId);
        user.setFunctionalId("111");
        user.setSchool(new School(new RegionalDirectorate("Norte 1"), "EE A"));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByFunctionalIdAndIdNot("111", userId)).thenReturn(false);

        service.update(userId, new UpdateUserRequest("Ana", Role.STUDENT, true, "111", null), UUID.randomUUID());

        assertEquals("111", user.getFunctionalId());
        assertNull(user.getSchool());
    }

    @Test
    void updateRejectsFunctionalIdOfAnotherUser() {
        UUID userId = UUID.randomUUID();
        User user = new User("Ana", "ana@sp.gov.br", "hash", Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.existsByFunctionalIdAndIdNot("222", userId)).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () ->
                service.update(userId, new UpdateUserRequest("Ana", Role.STUDENT, true, "222", null), UUID.randomUUID()));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }
}
