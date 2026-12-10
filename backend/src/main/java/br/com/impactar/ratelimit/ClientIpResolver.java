package br.com.impactar.ratelimit;

import br.com.impactar.ratelimit.RateLimitProperties.ClientIpStrategy;
import jakarta.servlet.http.HttpServletRequest;

/** IP do cliente conforme a topologia (Vercel -> Render hoje; ALB na AWS). */
public final class ClientIpResolver {

    private static final String FORWARDED_FOR = "X-Forwarded-For";

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request, ClientIpStrategy strategy) {
        if (strategy != ClientIpStrategy.REMOTE_ADDR) {
            String header = request.getHeader(FORWARDED_FOR);
            if (header != null && !header.isBlank()) {
                String[] parts = header.split(",");
                String ip = (strategy == ClientIpStrategy.FIRST_FORWARDED ? parts[0] : parts[parts.length - 1]).trim();
                if (!ip.isEmpty()) {
                    return ip;
                }
            }
        }
        return request.getRemoteAddr();
    }
}
