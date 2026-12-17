package br.com.impactar.config;

import java.util.Collection;
import java.util.List;

import br.com.impactar.ratelimit.RateLimitFilter;
import br.com.impactar.ratelimit.RateLimitProperties;
import br.com.impactar.ratelimit.RateLimiter;
import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Autenticação stateless via JWT (cookie httpOnly ou header Authorization).
 *
 * Primeiro acesso, nesta ordem (D5):
 * 1. Termo pendente (claim tc): apenas ROLE_TERMS_ACCEPTANCE_REQUIRED.
 *    Só chama /auth/me, /auth/session/events, /auth/terms/accept, /auth/logout e /auth/logout-all.
 * 2. Troca de senha pendente (claim mcp): apenas ROLE_PASSWORD_CHANGE_REQUIRED.
 *    Só chama /auth/me, /auth/session/events, /auth/terms/accept, /auth/change-password, /auth/logout e /auth/logout-all.
 *
 * CSRF desabilitado: cookie SameSite=Lax + API só aceita JSON
 * (formulário de outro site não consegue enviar application/json sem preflight).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";
    public static final String TERMS_ACCEPTANCE_REQUIRED = "TERMS_ACCEPTANCE_REQUIRED";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            BearerTokenResolver bearerTokenResolver,
                                            RateLimiter rateLimiter,
                                            RateLimitProperties rateLimitProperties) throws Exception {
        http
                // Limite por IP nas rotas públicas de /auth, antes de qualquer autenticação (S1-08).
                // Não é @Bean de propósito: assim o Spring Boot não o registra de novo fora da cadeia.
                .addFilterBefore(new RateLimitFilter(rateLimiter, rateLimitProperties),
                        BearerTokenAuthenticationFilter.class)
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Continuação de uma requisição já autorizada (encerramento do SSE)
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                        .requestMatchers("/error", "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/logout", "/auth/refresh",
                                "/auth/forgot-password",
                                "/auth/reset-password", "/auth/reset-password/validate").permitAll()
                        .requestMatchers(HttpMethod.GET, "/public/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/public/invites/*/signup",
                                "/public/signup/confirm").permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/me", "/auth/session/events").authenticated()
                        .requestMatchers(HttpMethod.POST, "/auth/terms/accept", "/auth/logout-all").authenticated()
                        .requestMatchers(HttpMethod.POST, "/auth/change-password")
                                .hasAnyRole(PASSWORD_CHANGE_REQUIRED, "ADMIN", "INSTRUCTOR", "STUDENT")
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/instructor/**").hasAnyRole("ADMIN", "INSTRUCTOR")
                        .anyRequest().hasAnyRole("ADMIN", "INSTRUCTOR", "STUDENT"))
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(bearerTokenResolver)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

        return http.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::authoritiesFrom);
        return converter;
    }

    private static Collection<GrantedAuthority> authoritiesFrom(Jwt jwt) {
        if (Boolean.TRUE.equals(jwt.getClaimAsBoolean("tc"))) {
            return List.of(new SimpleGrantedAuthority("ROLE_" + TERMS_ACCEPTANCE_REQUIRED));
        }
        if (Boolean.TRUE.equals(jwt.getClaimAsBoolean("mcp"))) {
            return List.of(new SimpleGrantedAuthority("ROLE_" + PASSWORD_CHANGE_REQUIRED));
        }
        String role = jwt.getClaimAsString("role");
        if (role == null || role.isBlank()) {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
