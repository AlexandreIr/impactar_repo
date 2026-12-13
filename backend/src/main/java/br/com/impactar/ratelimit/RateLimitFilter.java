package br.com.impactar.ratelimit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import br.com.impactar.ratelimit.RateLimitProperties.Limit;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limite por IP nas rotas públicas de autenticação. Roda antes da autenticação (SecurityConfig).
 * O limite por e-mail fica nos controllers (o e-mail vem no corpo JSON).
 * Excedeu: 429 + Retry-After, no formato ProblemDetail.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(String name, Limit limit) {
    }

    private final RateLimiter limiter;
    private final RateLimitProperties properties;
    private final Map<String, Rule> rulesByPath;

    public RateLimitFilter(RateLimiter limiter, RateLimitProperties properties) {
        this.limiter = limiter;
        this.properties = properties;
        Rule reset = new Rule("reset-ip", properties.resetPasswordPerIp());
        this.rulesByPath = Map.of(
                "/auth/login", new Rule("login-ip", properties.loginPerIp()),
                "/auth/forgot-password", new Rule("forgot-ip", properties.forgotPasswordPerIp()),
                // validar e redefinir consultam o mesmo token: compartilham o limite
                "/auth/reset-password", reset,
                "/auth/reset-password/validate", reset,
                "/auth/refresh", new Rule("refresh-ip", properties.refreshPerIp()));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.enabled()
                || !"POST".equalsIgnoreCase(request.getMethod())
                || !rulesByPath.containsKey(path(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Rule rule = rulesByPath.get(path(request));
        try {
            limiter.consume(rule.name(), ClientIpResolver.resolve(request, properties.clientIp()), rule.limit());
        } catch (RateLimitExceededException ex) {
            writeTooManyRequests(response, ex);
            return;
        }
        chain.doFilter(request, response);
    }

    static void writeTooManyRequests(HttpServletResponse response, RateLimitExceededException ex) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(ex.getRetryAfterSeconds()));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("""
                {"type":"about:blank","title":"Too Many Requests","status":429,"detail":"%s"}"""
                .formatted(ex.getMessage()));
    }

    private static String path(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
