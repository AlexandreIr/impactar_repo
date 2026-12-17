package br.com.impactar.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.UUID;

import br.com.impactar.user.Role;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class AuditLogTest {

    private final AuditStore store = mock(AuditStore.class);
    private final AuditLog auditLog = new AuditLog(store);
    private final UUID adminId = UUID.randomUUID();
    private final UUID targetId = UUID.randomUUID();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void login() {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none")
                .subject(adminId.toString()).claim("role", "ADMIN").build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, AuthorityUtils.NO_AUTHORITIES));
    }

    @Test
    void takesTheAuthorFromTheRequest() {
        login();

        auditLog.record(AuditAction.COURSE_DELETED, targetId, "Didática", null);

        verify(store).insert(adminId, Role.ADMIN, AuditAction.COURSE_DELETED, targetId, "Didática", null, null);
    }

    @Test
    void longTextsAreCutToFitTheColumns() {
        login();

        auditLog.record(AuditAction.TRAIL_COURSES_CHANGED, targetId, "t".repeat(300), "d".repeat(900));

        verify(store).insert(adminId, Role.ADMIN, AuditAction.TRAIL_COURSES_CHANGED, targetId,
                "t".repeat(199) + "…", null, "d".repeat(499) + "…");
    }

    @Test
    void neverRecordsAnAnonymousAction() {
        assertThrows(IllegalStateException.class,
                () -> auditLog.recordUser(AuditAction.USER_CREATED, targetId, null));
        verifyNoInteractions(store);
    }

    @Test
    void changesListOnlyWhatChanged() {
        Changes changes = new Changes()
                .add("nome", "Ana", "Ana Souza")
                .add("escola", null, null)
                .addWithValues("perfil", "Aluno", "Instrutor")
                .addWithValues("conta", "ativa", "ativa");

        assertEquals("Alterou: nome, perfil (Aluno → Instrutor)", changes.toString());
        assertTrue(new Changes().add("nome", "Ana", "Ana").isEmpty());
    }

    @Test
    void everyActionFitsTheColumnAndBelongsToOneCategory() {
        int total = 0;
        for (AuditCategory category : AuditCategory.values()) {
            List<String> names = AuditAction.namesOf(category);
            names.forEach(name -> assertTrue(name.length() <= 40, name));
            total += names.size();
        }
        assertEquals(AuditAction.values().length, total);
    }
}
