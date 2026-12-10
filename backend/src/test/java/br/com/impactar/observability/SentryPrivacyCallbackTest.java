package br.com.impactar.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.sentry.Breadcrumb;
import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.protocol.Message;
import io.sentry.protocol.Request;
import io.sentry.protocol.SentryException;
import io.sentry.protocol.User;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class SentryPrivacyCallbackTest {

    private final SentryPrivacyCallback callback = new SentryPrivacyCallback();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void removesPersonalDataAndAddsRequestId() {
        MDC.put(RequestIdFilter.MDC_KEY, "req-12345678");

        SentryEvent event = new SentryEvent();
        User user = new User();
        user.setEmail("ana@sp.gov.br");
        event.setUser(user);

        Request request = new Request();
        request.setUrl("https://api/redefinir-senha?token=segredo");
        request.setCookies("impactar_token=eyJa.eyJb.c2ln");
        request.setQueryString("token=segredo");
        request.setData("{\"password\":\"x\"}");
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "Bearer x");
        headers.put("Cookie", "impactar_refresh=y");
        headers.put("User-Agent", "Firefox");
        request.setHeaders(headers);
        event.setRequest(request);

        Message message = new Message();
        message.setFormatted("Login falhou para ana@sp.gov.br");
        event.setMessage(message);

        SentryException exception = new SentryException();
        exception.setValue("Usuário joao@sp.gov.br não encontrado");
        event.setExceptions(List.of(exception));

        Breadcrumb breadcrumb = new Breadcrumb();
        breadcrumb.setMessage("E-mail para maria@sp.gov.br");
        event.setBreadcrumbs(List.of(breadcrumb));

        SentryEvent result = callback.execute(event, new Hint());

        assertEquals("req-12345678", result.getTag("request_id"));
        assertNull(result.getUser());
        assertNull(result.getRequest().getCookies());
        assertNull(result.getRequest().getQueryString());
        assertNull(result.getRequest().getData());
        assertEquals("https://api/redefinir-senha?token=[Filtered]", result.getRequest().getUrl());
        assertFalse(result.getRequest().getHeaders().containsKey("Authorization"));
        assertFalse(result.getRequest().getHeaders().containsKey("Cookie"));
        assertTrue(result.getRequest().getHeaders().containsKey("User-Agent"));
        assertEquals("Login falhou para [email]", result.getMessage().getFormatted());
        assertEquals("Usuário [email] não encontrado", result.getExceptions().getFirst().getValue());
        assertEquals("E-mail para [email]", result.getBreadcrumbs().getFirst().getMessage());
    }
}
