package br.com.impactar.auth.session;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.auth.reset.ResetTokens;
import br.com.impactar.config.JwtProperties;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh tokens: emissão, rotação a cada uso, revogação e limpeza.
 *
 * - Rotação: o token usado é revogado e aponta para o sucessor.
 * - Reuso dentro de app.jwt.refresh-reuse-grace (10 s) após a rotação: aceito (abas/proxy em paralelo).
 * - Reuso depois disso: tratado como roubo; todas as sessões do usuário caem.
 * - Token encerrado por logout (sem sucessor): só recusado. É o outro dispositivo tentando renovar
 *   depois do logout geral; derrubar tudo de novo tiraria quem acabou de entrar.
 * - Derrubar sessões também soma 1 à versão de sessão: os JWTs já emitidos param de valer na hora.
 * - Usuário desativado ou removido: refresh recusado e sessões revogadas.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final String INVALID_SESSION = "Sessão expirada. Faça login novamente.";
    private static final Duration KEEP_EXPIRED = Duration.ofDays(30);
    /** Limite de saltos ao seguir a cadeia de rotação (dentro de 10 s, na prática são 1 ou 2). */
    private static final int MAX_CHAIN = 20;

    /** Resultado da rotação: usuário (para o novo JWT) e o novo refresh bruto (para o cookie). */
    public record Rotation(User user, String refreshToken) {
    }

    private final RefreshTokenRepository repository;
    private final UserRepository userRepository;
    private final JwtProperties properties;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public RefreshTokenService(RefreshTokenRepository repository,
                               UserRepository userRepository,
                               JwtProperties properties,
                               Clock clock,
                               ApplicationEventPublisher events) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.properties = properties;
        this.clock = clock;
        this.events = events;
    }

    /** Nova sessão (login). Retorna o valor bruto para o cookie. */
    @Transactional
    public String issue(UUID userId, String userAgent) {
        return create(userId, userAgent, clock.instant()).raw();
    }

    /**
     * Troca o refresh por um novo. noRollbackFor: a revogação por reuso precisa ser gravada
     * mesmo com o 401.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public Rotation rotate(String rawToken, String userAgent) {
        if (rawToken == null || rawToken.isBlank()) {
            throw ApiException.unauthorized(INVALID_SESSION);
        }
        Instant now = clock.instant();
        String hash = ResetTokens.hash(rawToken.trim());
        UUID userId = repository.findUserIdByTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized(INVALID_SESSION));

        // Usuário travado antes do token, na mesma ordem do revokeAll: um logout geral simultâneo
        // ou já terminou (token revogado) ou espera e derruba também o sucessor criado aqui.
        Optional<User> user = userRepository.findForUpdate(userId).filter(User::isActive);
        RefreshToken current = repository.findForUpdate(hash)
                .orElseThrow(() -> ApiException.unauthorized(INVALID_SESSION));

        if (current.isExpired(now)) {
            throw ApiException.unauthorized(INVALID_SESSION);
        }

        boolean concurrentRotation = current.isRecentlyRotated(now, properties.refreshReuseGrace());
        if (concurrentRotation && sessionEnded(current)) {
            // Rotacionado há pouco, mas a sessão foi encerrada depois (logout, reset de senha, desativação).
            throw ApiException.unauthorized(INVALID_SESSION);
        }
        if (current.isRevoked() && current.getReplacedBy() == null) {
            throw ApiException.unauthorized(INVALID_SESSION);
        }
        if (current.isRevoked() && !concurrentRotation) {
            int revoked = revokeAll(current.getUserId());
            log.warn("Refresh token revogado reutilizado (usuário {}): {} sessão(ões) revogada(s)",
                    current.getUserId(), revoked);
            throw ApiException.unauthorized(INVALID_SESSION);
        }

        if (user.isEmpty()) {
            revokeAll(current.getUserId());
            throw ApiException.unauthorized(INVALID_SESSION);
        }

        Created next = create(current.getUserId(), userAgent, now);
        if (!concurrentRotation) {
            current.rotateTo(next.token().getId(), now);
        }
        return new Rotation(user.get(), next.raw());
    }

    /** Logout desta sessão. Token desconhecido é ignorado (logout é idempotente). */
    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        repository.findByTokenHash(ResetTokens.hash(rawToken.trim()))
                .ifPresent(token -> token.revoke(clock.instant()));
    }

    /** Derruba todas as sessões do usuário na hora (logout geral, desativação, reset de senha). */
    @Transactional
    public int revokeAll(UUID userId) {
        invalidateAccessTokens(userId);
        return repository.revokeAllActive(userId, clock.instant());
    }

    /**
     * Derruba as outras sessões, mantendo a do refresh informado (troca de senha pelo usuário).
     * O JWT atual também cai: retorna a nova versão de sessão, para emitir outro.
     */
    @Transactional
    public long revokeAllExcept(UUID userId, String keepRawToken) {
        invalidateAccessTokens(userId);
        Optional<RefreshToken> keep = keepRawToken == null || keepRawToken.isBlank()
                ? Optional.empty()
                : repository.findByTokenHash(ResetTokens.hash(keepRawToken.trim()))
                        .filter(token -> token.getUserId().equals(userId));
        if (keep.isPresent()) {
            repository.revokeAllActiveExcept(userId, keep.get().getId(), clock.instant());
        } else {
            repository.revokeAllActive(userId, clock.instant());
        }
        return userRepository.findActiveSessionVersion(userId)
                .orElseThrow(() -> ApiException.unauthorized(INVALID_SESSION));
    }

    /** Todo JWT já emitido passa a dar 401; as telas abertas são avisadas após o commit. */
    private void invalidateAccessTokens(UUID userId) {
        userRepository.incrementSessionVersion(userId);
        events.publishEvent(new SessionsRevokedEvent(userId));
    }

    /** Todo dia, 3h15 em São Paulo: apaga tokens expirados há mais de 30 dias. */
    @Scheduled(cron = "${app.jwt.refresh-purge-cron:0 15 3 * * *}", zone = "America/Sao_Paulo")
    @Transactional
    public void purgeExpired() {
        int deleted = repository.deleteExpiredBefore(clock.instant().minus(KEEP_EXPIRED));
        log.info("Refresh tokens: {} expirado(s) removido(s)", deleted);
    }

    private record Created(RefreshToken token, String raw) {
    }

    /**
     * Segue a cadeia de rotação a partir do token informado até o mais recente.
     * true = a sessão foi encerrada (último token revogado sem sucessor, ou cadeia quebrada);
     * false = a sessão segue ativa, só foi renovada (ex.: proxy.ts e axios renovando juntos).
     */
    private boolean sessionEnded(RefreshToken token) {
        RefreshToken cursor = token;
        for (int i = 0; i < MAX_CHAIN; i++) {
            UUID next = cursor.getReplacedBy();
            if (next == null) {
                return cursor.isRevoked();
            }
            Optional<RefreshToken> successor = repository.findById(next);
            if (successor.isEmpty()) {
                return true;
            }
            cursor = successor.get();
        }
        return true;
    }

    private Created create(UUID userId, String userAgent, Instant now) {
        String raw = ResetTokens.generate();
        RefreshToken token = repository.save(new RefreshToken(
                userId, ResetTokens.hash(raw), now, properties.refreshExpiration(), userAgent));
        return new Created(token, raw);
    }
}
