package br.com.impactar.auth;

import java.util.UUID;

import br.com.impactar.auth.dto.ChangePasswordRequest;
import br.com.impactar.auth.dto.LoginRequest;
import br.com.impactar.auth.dto.MeResponse;
import br.com.impactar.auth.dto.UpdateProfileRequest;
import br.com.impactar.auth.session.RefreshTokenService;
import br.com.impactar.consent.ConsentService;
import br.com.impactar.consent.dto.AcceptTermsRequest;
import br.com.impactar.ratelimit.RateLimitProperties;
import br.com.impactar.ratelimit.RateLimiter;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/auth/login            -> cookies de acesso (15 min) + refresh (7 dias) e retorna o usuário
 * POST /api/auth/refresh          -> troca o refresh por um novo par de cookies (204); 401 limpa os cookies
 * POST /api/auth/logout           -> revoga o refresh desta sessão e apaga os cookies
 * POST /api/auth/logout-all       -> revoga todas as sessões do usuário e apaga os cookies
 * GET  /api/auth/me               -> usuário da sessão (inclui versão e aceite do termo)
 * POST /api/auth/terms/accept     -> aceita o termo vigente + novo JWT (tc=false); 409 se a versão mudou
 * POST /api/auth/change-password  -> troca senha + novo JWT (mcp=false); derruba as outras sessões
 * PUT  /api/auth/profile          -> atualiza nome + novo JWT
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final String LOGIN_EMAIL_RULE = "login-email";

    private final AuthService authService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthCookieFactory cookieFactory;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimits;
    private final ConsentService consentService;

    public AuthController(AuthService authService,
                          JwtService jwtService,
                          RefreshTokenService refreshTokenService,
                          AuthCookieFactory cookieFactory,
                          RateLimiter rateLimiter,
                          RateLimitProperties rateLimits,
                          ConsentService consentService) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.cookieFactory = cookieFactory;
        this.rateLimiter = rateLimiter;
        this.rateLimits = rateLimits;
        this.consentService = consentService;
    }

    @PostMapping("/login")
    public ResponseEntity<MeResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        // 5 tentativas por e-mail a cada 15 min; login com sucesso zera o contador
        String email = User.normalizeEmail(request.email());
        rateLimiter.consume(LOGIN_EMAIL_RULE, email, rateLimits.loginPerEmail());
        User user = authService.authenticate(email, request.password());
        rateLimiter.reset(LOGIN_EMAIL_RULE, email);
        String refresh = refreshTokenService.issue(user.getId(), userAgent(http));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.access(jwtService.issue(user)).toString())
                .header(HttpHeaders.SET_COOKIE, cookieFactory.refresh(refresh).toString())
                .body(meOf(user));
    }

    /** Público: lê só o cookie de refresh. Chamado pelo axios (401) e pelo proxy.ts do Next. */
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(HttpServletRequest http) {
        try {
            RefreshTokenService.Rotation rotation = refreshTokenService.rotate(
                    cookieFactory.readRefresh(http).orElse(null), userAgent(http));
            return ResponseEntity.noContent()
                    .header(HttpHeaders.SET_COOKIE, cookieFactory.access(jwtService.issue(rotation.user())).toString())
                    .header(HttpHeaders.SET_COOKIE, cookieFactory.refresh(rotation.refreshToken()).toString())
                    .build();
        } catch (ApiException ex) {
            return ResponseEntity.status(ex.getStatus())
                    .header(HttpHeaders.SET_COOKIE, cookieFactory.clearAccess().toString())
                    .header(HttpHeaders.SET_COOKIE, cookieFactory.clearRefresh().toString())
                    .body(ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest http) {
        refreshTokenService.revoke(cookieFactory.readRefresh(http).orElse(null));
        return clearSession();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal Jwt jwt) {
        refreshTokenService.revokeAll(userId(jwt));
        return clearSession();
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return meOf(authService.getActiveUser(userId(jwt)));
    }

    /** Aceite do termo (LGPD). Vem antes da troca de senha no primeiro acesso (D5). */
    @PostMapping("/terms/accept")
    public ResponseEntity<MeResponse> acceptTerms(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody AcceptTermsRequest request,
                                                  HttpServletRequest http) {
        User user = authService.getActiveUser(userId(jwt));
        consentService.accept(user.getId(), request.version(), userAgent(http));
        return withNewAccessToken(user);
    }

    @PostMapping("/change-password")
    public ResponseEntity<MeResponse> changePassword(@AuthenticationPrincipal Jwt jwt,
                                                     @Valid @RequestBody ChangePasswordRequest request,
                                                     HttpServletRequest http) {
        User user = authService.changePassword(userId(jwt), request.currentPassword(), request.newPassword(),
                cookieFactory.readRefresh(http).orElse(null));
        return withNewAccessToken(user);
    }

    /** Atualiza o nome e renova o JWT (o nome também vai no token). O refresh continua o mesmo. */
    @PutMapping("/profile")
    public ResponseEntity<MeResponse> updateProfile(@AuthenticationPrincipal Jwt jwt,
                                                    @Valid @RequestBody UpdateProfileRequest request) {
        return withNewAccessToken(authService.updateProfile(userId(jwt), request.name()));
    }

    private ResponseEntity<MeResponse> withNewAccessToken(User user) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.access(jwtService.issue(user)).toString())
                .body(meOf(user));
    }

    private MeResponse meOf(User user) {
        return MeResponse.from(user, consentService.currentVersion(), consentService.hasAcceptedCurrent(user.getId()));
    }

    private ResponseEntity<Void> clearSession() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clearAccess().toString())
                .header(HttpHeaders.SET_COOKIE, cookieFactory.clearRefresh().toString())
                .build();
    }

    private static String userAgent(HttpServletRequest http) {
        return http.getHeader(HttpHeaders.USER_AGENT);
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
