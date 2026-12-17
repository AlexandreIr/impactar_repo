package br.com.impactar.ratelimit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import br.com.impactar.ratelimit.RateLimitProperties.ClientIpStrategy;
import br.com.impactar.ratelimit.RateLimitProperties.Limit;
import jakarta.servlet.ServletException;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

    private static RateLimitProperties properties(ClientIpStrategy strategy) {
        return new RateLimitProperties(true, strategy,
                Limit.parse("3/1m"), Limit.parse("5/15m"),
                Limit.parse("2/1h"), Limit.parse("3/1h"),
                Limit.parse("2/1h"), Limit.parse("4/1m"),
                Limit.parse("2/1h"), Limit.parse("3/1h"), Limit.parse("2/1h"),
                Limit.parse("3/1m"), Limit.parse("5/1m"));
    }

    private final RateLimitFilter filter = new RateLimitFilter(
            new RateLimiter(true, new FakeTimeMeter()), properties(ClientIpStrategy.FIRST_FORWARDED));

    private static MockHttpServletRequest post(String path, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api" + path);
        request.setContextPath("/api");
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    private static MockHttpServletRequest get(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api" + path);
        request.setContextPath("/api");
        request.addHeader("X-Forwarded-For", "200.1.1.1");
        return request;
    }

    private MockHttpServletResponse run(MockHttpServletRequest request) throws ServletException, IOException {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void blocksLoginAfterIpLimitWithRetryAfter() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals(200, run(post("/auth/login", "200.1.1.1")).getStatus());
        }

        MockHttpServletResponse blocked = run(post("/auth/login", "200.1.1.1"));

        assertEquals(429, blocked.getStatus());
        assertEquals("60", blocked.getHeader("Retry-After"));
        assertEquals("application/problem+json", blocked.getContentType().split(";")[0]);
        assertTrue(blocked.getContentAsString().contains("\"status\":429"));
    }

    @Test
    void otherIpsAreNotAffected() throws Exception {
        for (int i = 0; i < 4; i++) {
            run(post("/auth/login", "200.1.1.1"));
        }

        assertEquals(200, run(post("/auth/login", "200.2.2.2, 76.76.21.21")).getStatus());
    }

    @Test
    void resetAndValidateShareTheSameLimit() throws Exception {
        assertEquals(200, run(post("/auth/reset-password/validate", "200.1.1.1")).getStatus());
        assertEquals(200, run(post("/auth/reset-password", "200.1.1.1")).getStatus());

        assertEquals(429, run(post("/auth/reset-password/validate", "200.1.1.1")).getStatus());
    }

    @Test
    void inviteRoutesHaveSeparateLimitsSharedByEveryToken() throws Exception {
        assertEquals(200, run(post("/public/invites/aaa/signup", "200.1.1.1")).getStatus());
        assertEquals(200, run(post("/public/invites/bbb/signup", "200.1.1.1")).getStatus());
        assertEquals(429, run(post("/public/invites/ccc/signup", "200.1.1.1")).getStatus());

        for (int i = 0; i < 3; i++) {
            assertEquals(200, run(get("/public/invites/token" + i)).getStatus());
        }
        assertEquals(429, run(get("/public/invites/outro")).getStatus());

        for (int i = 0; i < 5; i++) {
            assertEquals(200, run(get("/public/invites/aaa/schools")).getStatus());
        }
        assertEquals(429, run(get("/public/invites/aaa/schools")).getStatus());

        assertEquals(200, run(post("/public/signup/confirm", "200.1.1.1")).getStatus());
        assertEquals(200, run(post("/public/signup/confirm", "200.1.1.1")).getStatus());
        assertEquals(429, run(post("/public/signup/confirm", "200.1.1.1")).getStatus());
    }

    @Test
    void encodedPathDoesNotEscapeTheLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            run(post("/auth/login", "200.1.1.1"));
        }
        assertEquals(429, run(post("/auth/lo%67in", "200.1.1.1")).getStatus());
    }

    @Test
    void routesOutsidePublicAuthAreNotLimited() throws Exception {
        for (int i = 0; i < 10; i++) {
            assertEquals(200, run(post("/auth/change-password", "200.1.1.1")).getStatus());
            assertEquals(200, run(post("/learning/progress", "200.1.1.1")).getStatus());
        }
        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/auth/login");
        get.setContextPath("/api");
        for (int i = 0; i < 10; i++) {
            assertEquals(200, run(get).getStatus());
        }
    }

    @Test
    void clientIpStrategies() {
        MockHttpServletRequest request = post("/auth/login", "200.1.1.1, 76.76.21.21");
        request.setRemoteAddr("10.0.0.5");

        assertEquals("200.1.1.1", ClientIpResolver.resolve(request, ClientIpStrategy.FIRST_FORWARDED));
        assertEquals("76.76.21.21", ClientIpResolver.resolve(request, ClientIpStrategy.LAST_FORWARDED));
        assertEquals("10.0.0.5", ClientIpResolver.resolve(request, ClientIpStrategy.REMOTE_ADDR));

        MockHttpServletRequest direct = post("/auth/login", null);
        direct.setRemoteAddr("10.0.0.9");
        assertEquals("10.0.0.9", ClientIpResolver.resolve(direct, ClientIpStrategy.FIRST_FORWARDED));
    }
}
