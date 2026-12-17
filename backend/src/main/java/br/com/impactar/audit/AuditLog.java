package br.com.impactar.audit;

import java.util.UUID;

import br.com.impactar.auth.CurrentUser;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registra uma ação no log de auditoria (S4-05), com o autor da requisição atual.
 *
 * Sempre dentro da transação da própria ação (MANDATORY): se a ação falhar, o registro some junto;
 * se o registro falhar, a ação é desfeita. Nunca passe nome, e-mail ou ID funcional em label ou details:
 * para pessoas, use o id do usuário.
 */
@Component
public class AuditLog {

    static final int MAX_LABEL = 200;
    static final int MAX_DETAILS = 500;

    private final AuditStore store;

    public AuditLog(AuditStore store) {
        this.store = store;
    }

    /** Ação sobre um item (curso, aula, trilha, convite) ou sem item (importação, exportação: id e label null). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditAction action, UUID targetId, String targetLabel, String details) {
        insert(action, targetId, targetLabel, null, details);
    }

    /** Ação sobre um usuário. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordUser(AuditAction action, UUID userId, String details) {
        insert(action, null, null, userId, details);
    }

    /** Ação sobre um item e um usuário (ex.: remover a trilha de um aluno). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordForUser(AuditAction action, UUID targetId, String targetLabel, UUID userId, String details) {
        insert(action, targetId, targetLabel, userId, details);
    }

    private void insert(AuditAction action, UUID targetId, String targetLabel, UUID userId, String details) {
        CurrentUser actor = currentUser();
        store.insert(actor.id(), actor.role(), action, targetId, limit(targetLabel, MAX_LABEL), userId,
                limit(details, MAX_DETAILS));
    }

    private static CurrentUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            return CurrentUser.from(token.getToken());
        }
        throw new IllegalStateException("Ação auditada sem usuário autenticado.");
    }

    static String limit(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
