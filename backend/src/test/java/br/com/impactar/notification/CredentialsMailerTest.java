package br.com.impactar.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import br.com.impactar.auth.TemporaryPasswordGenerator;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

class CredentialsMailerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final Pattern PASSWORD_LINE = Pattern.compile("Senha provisória: (\\S+)");

    private final EmailService emailService = mock(EmailService.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final CredentialsMailer mailer = new CredentialsMailer(emailService, userRepository, passwordEncoder,
            new TemporaryPasswordGenerator(), mock(PlatformTransactionManager.class), "https://impactar.com.br/");

    private User user() {
        User user = new User("Ana", "ana@sp.gov.br", passwordEncoder.encode("inutilizavel"), Role.STUDENT);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        Mockito.when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        return user;
    }

    private static EmailOutbox row(EmailKind kind, User user) {
        return EmailOutbox.generated(kind, user.getEmail(), "Seu acesso", user.getId(), NOW);
    }

    @Test
    void queueReplacesPendingCredentialsBeforeEnqueueing() {
        User user = user();

        mailer.queueAccessReset(user);

        InOrder order = inOrder(emailService);
        order.verify(emailService).cancelPending(eq(user.getId()), any(), anyString());
        order.verify(emailService).enqueueGenerated(EmailKind.CREDENTIALS_RESET, "ana@sp.gov.br",
                "Nova senha provisória — impactar", user.getId());
    }

    @Test
    void buildGeneratesPasswordAtSendTimeAndStoresOnlyItsHash() {
        User user = user();

        OutgoingEmail email = mailer.build(row(EmailKind.CREDENTIALS_WELCOME, user));

        Matcher matcher = PASSWORD_LINE.matcher(email.text());
        assertTrue(matcher.find());
        String password = matcher.group(1);
        assertTrue(passwordEncoder.matches(password, user.getPasswordHash()));
        assertTrue(user.isMustChangePassword());
        assertTrue(email.html().contains(password));
        assertEquals("ana@sp.gov.br", email.to());
    }

    @Test
    void eachAttemptGeneratesANewPassword() {
        User user = user();

        String first = mailer.build(row(EmailKind.CREDENTIALS_WELCOME, user)).text();
        String firstHash = user.getPasswordHash();
        String second = mailer.build(row(EmailKind.CREDENTIALS_WELCOME, user)).text();

        assertFalse(first.equals(second));
        assertFalse(firstHash.equals(user.getPasswordHash()));
    }

    @Test
    void cancelledWhenUserAlreadySetOwnPassword() {
        User user = user();
        user.changePassword(passwordEncoder.encode("MinhaSenha@1"));
        String hash = user.getPasswordHash();

        assertThrows(EmailCancelledException.class, () -> mailer.build(row(EmailKind.CREDENTIALS_WELCOME, user)));
        assertEquals(hash, user.getPasswordHash(), "senha escolhida pelo usuário não é trocada");
    }

    @Test
    void cancelledWhenUserInactiveOrRemoved() {
        User user = user();
        user.setActive(false);
        assertThrows(EmailCancelledException.class, () -> mailer.build(row(EmailKind.CREDENTIALS_RESET, user)));

        UUID removed = UUID.randomUUID();
        Mockito.when(userRepository.findById(removed)).thenReturn(Optional.empty());
        assertThrows(EmailCancelledException.class, () -> mailer.build(
                EmailOutbox.generated(EmailKind.CREDENTIALS_RESET, "x@sp.gov.br", "S", removed, NOW)));
    }
}
