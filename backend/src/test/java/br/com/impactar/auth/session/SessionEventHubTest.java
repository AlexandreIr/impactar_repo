package br.com.impactar.auth.session;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class SessionEventHubTest {

    private final SseEmitter phone = mock(SseEmitter.class);
    private final SseEmitter laptop = mock(SseEmitter.class);
    private final SseEmitter someoneElse = mock(SseEmitter.class);
    private final Queue<SseEmitter> next = new ArrayDeque<>(List.of(phone, laptop, someoneElse));

    private final SessionEventHub hub = new SessionEventHub() {
        @Override
        SseEmitter newEmitter() {
            return next.remove();
        }
    };

    @Test
    void notifiesEveryConnectionOfThatUserOnly() throws IOException {
        UUID user = UUID.randomUUID();
        hub.open(user);
        hub.open(user);
        hub.open(UUID.randomUUID());

        hub.onSessionsRevoked(new SessionsRevokedEvent(user));

        verify(phone, times(2)).send(any(SseEmitter.SseEventBuilder.class));     // ready + session-revoked
        verify(laptop, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        verify(phone).complete();
        verify(laptop).complete();
        verify(someoneElse, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        verify(someoneElse, never()).complete();
    }

    @Test
    void shutdownClosesOpenConnections() {
        hub.open(UUID.randomUUID());

        hub.closeAll();

        verify(phone).complete();
    }
}
