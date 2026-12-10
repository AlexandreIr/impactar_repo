package br.com.impactar.observability;

import java.util.Map;
import java.util.Set;

import io.sentry.Breadcrumb;
import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.SentryOptions;
import io.sentry.protocol.Message;
import io.sentry.protocol.Request;
import io.sentry.protocol.SentryException;

import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * Último filtro antes de um evento sair para o Sentry (LGPD):
 * - remove cookies, corpo, query string e headers sensíveis da requisição;
 * - mascara e-mails, JWTs e parâmetros token/senha em mensagens, exceções e breadcrumbs;
 * - remove o usuário (o id, se necessário, vai como tag pseudônima no futuro);
 * - acrescenta a tag request_id para cruzar com os logs.
 * O starter do Sentry registra automaticamente beans BeforeSendCallback.
 */
@Component
public class SentryPrivacyCallback implements SentryOptions.BeforeSendCallback {

    private static final Set<String> SENSITIVE_HEADERS =
            Set.of("authorization", "cookie", "set-cookie", "x-forwarded-for", "x-real-ip");

    @Override
    public SentryEvent execute(SentryEvent event, Hint hint) {
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) {
            event.setTag("request_id", requestId);
        }

        event.setUser(null);
        scrubRequest(event.getRequest());

        Message message = event.getMessage();
        if (message != null) {
            message.setFormatted(PrivacyScrubber.scrub(message.getFormatted()));
            message.setMessage(PrivacyScrubber.scrub(message.getMessage()));
            message.setParams(null);
        }

        if (event.getExceptions() != null) {
            for (SentryException exception : event.getExceptions()) {
                exception.setValue(PrivacyScrubber.scrub(exception.getValue()));
            }
        }

        if (event.getBreadcrumbs() != null) {
            for (Breadcrumb breadcrumb : event.getBreadcrumbs()) {
                breadcrumb.setMessage(PrivacyScrubber.scrub(breadcrumb.getMessage()));
            }
        }
        return event;
    }

    private static void scrubRequest(Request request) {
        if (request == null) {
            return;
        }
        request.setCookies(null);
        request.setData(null);
        request.setQueryString(null);
        request.setUrl(PrivacyScrubber.scrub(request.getUrl()));
        Map<String, String> headers = request.getHeaders();
        if (headers != null) {
            headers.keySet().removeIf(name -> SENSITIVE_HEADERS.contains(name.toLowerCase()));
        }
    }
}
