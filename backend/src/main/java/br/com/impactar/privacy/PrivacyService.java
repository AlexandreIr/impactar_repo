package br.com.impactar.privacy;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import br.com.impactar.audit.AuditAction;
import br.com.impactar.audit.AuditLog;
import br.com.impactar.auth.TemporaryPasswordGenerator;
import br.com.impactar.auth.session.RefreshTokenService;
import br.com.impactar.privacy.dto.DeletionRequestResponse;
import br.com.impactar.privacy.dto.DeletionStatusResponse;
import br.com.impactar.shared.ApiException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Direitos do titular (S5-02, LGPD): exportar os próprios dados e pedir a exclusão.
 * Só o titular pede (D6); o admin efetiva o pedido, sem poder iniciar um (D8).
 * A exclusão é uma anonimização (D2): certificados emitidos ficam como estão (D7).
 */
@Service
public class PrivacyService {

    static final String ANONYMIZED_NAME = "Usuário removido";

    private static final Logger log = LoggerFactory.getLogger(PrivacyService.class);

    private final PrivacyStore store;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final AuditLog auditLog;
    private final Clock clock;

    public PrivacyService(PrivacyStore store,
                          RefreshTokenService refreshTokenService,
                          PasswordEncoder passwordEncoder,
                          TemporaryPasswordGenerator passwordGenerator,
                          AuditLog auditLog,
                          Clock clock) {
        this.store = store;
        this.refreshTokenService = refreshTokenService;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.auditLog = auditLog;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ titular

    /** Todos os dados do titular, por seção, com datas em ISO-8601. */
    @Transactional(readOnly = true)
    public Map<String, Object> export(UUID userId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("geradoEm", clock.instant().toString());
        data.put("cadastro", plain(store.profile(userId)));
        PrivacyStore.EXPORT_SQL.keySet().stream().sorted().forEach(section ->
                data.put(section, store.section(section, userId).stream().map(PrivacyService::plain).toList()));
        data.put("pedidoDeExclusaoAberto", store.pendingSince(userId).map(Instant::toString).orElse(null));
        return data;
    }

    @Transactional(readOnly = true)
    public DeletionStatusResponse status(UUID userId) {
        return store.pendingSince(userId)
                .map(since -> new DeletionStatusResponse(true, since))
                .orElse(DeletionStatusResponse.NONE);
    }

    /** Repetir o pedido não cria outro: devolve o que já está aberto. */
    @Transactional
    public DeletionStatusResponse request(UUID userId) {
        store.insertRequest(userId, clock.instant());
        log.info("Pedido de exclusão de dados aberto pelo titular {}", userId);
        return status(userId);
    }

    @Transactional
    public void cancel(UUID userId) {
        if (!store.cancelRequest(userId, clock.instant())) {
            throw ApiException.notFound("Você não tem pedido de exclusão aberto.");
        }
    }

    // ------------------------------------------------------------------ admin

    @Transactional(readOnly = true)
    public List<DeletionRequestResponse> pending() {
        return store.pending();
    }

    /** Efetiva o pedido do titular (D8). Irreversível. */
    @Transactional
    public void complete(UUID requestId, UUID adminId) {
        UUID userId = store.lockPending(requestId)
                .orElseThrow(() -> ApiException.notFound("Pedido não encontrado ou já resolvido."));
        if (userId.equals(adminId)) {
            throw ApiException.conflict("Outro administrador precisa efetivar o seu pedido.");
        }
        Instant now = clock.instant();

        // Derruba as sessões abertas antes de trocar o e-mail
        refreshTokenService.revokeAll(userId);
        store.anonymize(userId, store.email(userId), anonymizedEmail(userId), unusablePassword(), now);
        store.markCompleted(requestId, adminId, now);
        auditLog.recordUser(AuditAction.USER_ANONYMIZED, userId, "A pedido do titular");
        log.info("Dados do titular {} anonimizados", userId);
    }

    /** Único (usa o id) e de um domínio que não recebe e-mail (.invalid, RFC 2606). */
    static String anonymizedEmail(UUID userId) {
        return "removido-" + userId + "@invalid";
    }

    /** Ninguém conhece a senha: a conta não volta a entrar. */
    private String unusablePassword() {
        return passwordEncoder.encode(passwordGenerator.generate() + passwordGenerator.generate());
    }

    /** Datas do banco viram texto ISO; o resto vai como está. */
    static Map<String, Object> plain(Map<String, Object> row) {
        return row.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entry -> plainValue(entry.getValue()), (a, b) -> a, LinkedHashMap::new));
    }

    private static Object plainValue(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant().toString();
        }
        if (value instanceof Date date) {
            return date.toLocalDate().toString();
        }
        return value == null ? "" : value;
    }
}
