package br.com.impactar.auth.session;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Telas abertas (SSE) por usuário. Só acelera o redirecionamento ao login: quem bloqueia o acesso
 * é o SessionVersionValidator, mesmo que o aviso se perca.
 *
 * Cada conexão dura LIFETIME e o navegador reconecta sozinho; a reconexão revalida o JWT.
 * Fica em memória: com várias instâncias (AWS), telas ligadas a outra instância caem na reconexão.
 * Para ser imediato também nesse caso, propagar o SessionsRevokedEvent por Redis pub/sub.
 */
@Component
public class SessionEventHub {

    /** Abaixo dos timeouts de conexão dos proxies (Vercel, Render). */
    static final Duration LIFETIME = Duration.ofSeconds(55);
    private static final long RECONNECT_MS = 500;

    private final Map<UUID, Set<SseEmitter>> connections = new ConcurrentHashMap<>();

    public SseEmitter open(UUID userId) {
        SseEmitter emitter = newEmitter();
        connections.compute(userId, (id, current) -> {
            Set<SseEmitter> set = current == null ? ConcurrentHashMap.newKeySet() : current;
            set.add(emitter);
            return set;
        });
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onError(error -> remove(userId, emitter));
        emitter.onTimeout(emitter::complete);

        // Envia algo já: os proxies só entregam os headers ao navegador com o primeiro byte
        send(emitter, "ready", false);
        return emitter;
    }

    /** Depois do commit: quando a tela consultar a API, a versão nova já está valendo. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSessionsRevoked(SessionsRevokedEvent event) {
        Set<SseEmitter> revoked = connections.remove(event.userId());
        if (revoked != null) {
            revoked.forEach(this::notifyRevoked);
        }
    }

    /** Avisa uma única conexão (sessão derrubada enquanto ela era aberta). */
    public void notifyRevoked(SseEmitter emitter) {
        send(emitter, "session-revoked", true);
    }

    /** Sem isto, o desligamento gracioso esperaria as conexões abertas a cada deploy. */
    @EventListener(ContextClosedEvent.class)
    public void closeAll() {
        connections.values().forEach(set -> set.forEach(SseEmitter::complete));
        connections.clear();
    }

    /** Sobrescrito nos testes. */
    SseEmitter newEmitter() {
        return new SseEmitter(LIFETIME.toMillis());
    }

    private static void send(SseEmitter emitter, String event, boolean complete) {
        try {
            emitter.send(SseEmitter.event().name(event).reconnectTime(RECONNECT_MS).data("{}"));
            if (complete) {
                emitter.complete();
            }
        } catch (IOException | IllegalStateException ex) {
            // Navegador já desconectou: nada a avisar; onError/onCompletion limpam o registro
        }
    }

    private void remove(UUID userId, SseEmitter emitter) {
        connections.computeIfPresent(userId, (id, set) -> {
            set.remove(emitter);
            return set.isEmpty() ? null : set;
        });
    }
}
