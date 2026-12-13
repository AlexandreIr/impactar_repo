package br.com.impactar.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void putsIdInMdcDuringRequestAndInResponseHeader() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(new MockHttpServletRequest(), response, (req, res) -> seen.set(MDC.get(RequestIdFilter.MDC_KEY)));

        assertEquals(36, seen.get().length(), "UUID gerado");
        assertEquals(seen.get(), response.getHeader(RequestIdFilter.HEADER));
        assertNull(MDC.get(RequestIdFilter.MDC_KEY), "MDC limpo após a requisição");
    }

    @Test
    void reusesSafeIncomingIdAndRejectsUnsafe() {
        assertEquals("abc-123-def-456", RequestIdFilter.resolve("abc-123-def-456"));
        assertNotEquals("<script>alert(1)</script>", RequestIdFilter.resolve("<script>alert(1)</script>"));
        assertNotEquals("x\nFORGED LOG", RequestIdFilter.resolve("x\nFORGED LOG"));
        assertEquals(36, RequestIdFilter.resolve(null).length());
    }
}
