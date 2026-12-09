package br.com.impactar.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import br.com.impactar.config.JwtProperties;
import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;

class AuthCookieFactoryTest {

    private final AuthCookieFactory factory = new AuthCookieFactory(new JwtProperties("x".repeat(32),
            Duration.ofMinutes(15), "impactar_token", true, Duration.ofDays(7), "impactar_refresh",
            Duration.ofSeconds(10)));

    @Test
    void accessAndRefreshCookiesAreHttpOnlyLaxSecureOnRootPath() {
        ResponseCookie access = factory.access("jwt");
        ResponseCookie refresh = factory.refresh("raw");

        for (ResponseCookie cookie : new ResponseCookie[] {access, refresh}) {
            assertTrue(cookie.isHttpOnly());
            assertTrue(cookie.isSecure());
            assertEquals("Lax", cookie.getSameSite());
            assertEquals("/", cookie.getPath(), "o proxy.ts do Next precisa receber o refresh nas páginas");
        }
        assertEquals(Duration.ofMinutes(15), access.getMaxAge());
        assertEquals(Duration.ofDays(7), refresh.getMaxAge());
    }

    @Test
    void clearCookiesExpireImmediately() {
        assertEquals(Duration.ZERO, factory.clearAccess().getMaxAge());
        assertEquals(Duration.ZERO, factory.clearRefresh().getMaxAge());
        assertEquals("impactar_refresh", factory.clearRefresh().getName());
    }

    @Test
    void readsRefreshCookie() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("impactar_token", "jwt"), new Cookie("impactar_refresh", "raw"));

        assertEquals("raw", factory.readRefresh(request).orElseThrow());
        assertTrue(factory.readRefresh(new MockHttpServletRequest()).isEmpty());
    }
}
