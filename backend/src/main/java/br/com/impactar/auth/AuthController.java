package br.com.impactar.auth;

import java.util.UUID;

import br.com.impactar.auth.dto.ChangePasswordRequest;
import br.com.impactar.auth.dto.LoginRequest;
import br.com.impactar.auth.dto.MeResponse;
import br.com.impactar.auth.dto.UpdateProfileRequest;
import br.com.impactar.auth.session.RefreshTokenService;
import br.com.impactar.auth.session.SessionEventHub;
import br.com.impactar.auth.session.SessionVersionValidator;
import br.com.impactar.consent.ConsentService;
import br.com.impactar.consent.dto.AcceptTermsRequest;
import br.com.impactar.ratelimit.RateLimitProperties;
import br.com.impactar.ratelimit.RateLimiter;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * POST /api/auth/login            -> cookies de acesso (15 min) + refresh (7 dias) e retorna o usuário
 * POST /api/auth/refresh          -> troca o refresh por um novo par de cookies (204); 401 limpa os cookies
 * POST /api/auth/logout           -> revoga o refresh desta sessão e apaga os cookies
 * POST /api/auth/logout-all       -> derruba na hora todas as sessões do usuário e apaga os cookies
 * GET  /api/auth/session/events   -> SSE: avisa a tela aberta quando a sessão é derrubada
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
    private final SessionEventHub sessionEventHub;
    private final SessionVersionValidator sessionVersionValidator;

    public AuthController(AuthService authService,
                          JwtService jwtService,
                          RefreshTokenService refreshTokenService,
                          AuthCookieFactory cookieFactory,
                          RateLimiter rateLimiter,
                          RateLimitProperties rateLimits,
                          ConsentService consentService,
                          SessionEventHub sessionEventHub,
                          SessionVersionValidator sessionVersionValidator) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.cookieFactory = cookieFactory;
        this.rateLimiter = rateLimiter;
        this.rateLimits = rateLimits;
        this.consentService = consentService;
        this.sessionEventHub = sessionEventHub;
        this.sessionVersionValidator = sessionVersionValidator;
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

    /** Evento session-revoked = o front confere a sessão e, se ela caiu, vai para o login. */
    @GetMapping(path = "/session/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> sessionEvents(@AuthenticationPrincipal Jwt jwt) {
        SseEmitter emitter = sessionEventHub.open(userId(jwt));
        // Logout geral entre a autenticação e o registro da conexão: o aviso já teria passado
        if (!sessionVersionValidator.isCurrent(jwt)) {
            sessionEventHub.notifyRevoked(emitter);
        }
        return ResponseEntity.ok()
                // no-transform: impede a compressão do Next/CDN, que seguraria os eventos
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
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
        return withNewAccessToken(user, sessionVersion(jwt));
    }

    @PostMapping("/change-password")
    public ResponseEntity<MeResponse> changePassword(@AuthenticationPrincipal Jwt jwt,
                                                     @Valid @RequestBody ChangePasswordRequest request,
                                                     HttpServletRequest http) {
        AuthService.PasswordChange change = authService.changePassword(userId(jwt), request.currentPassword(),
                request.newPassword(), cookieFactory.readRefresh(http).orElse(null));
        return withNewAccessToken(change.user(), change.sessionVersion());
    }

    /** Atualiza o nome e renova o JWT (o nome também vai no token). O refresh continua o mesmo. */
    @PutMapping("/profile")
    public ResponseEntity<MeResponse> updateProfile(@AuthenticationPrincipal Jwt jwt,
                                                    @Valid @RequestBody UpdateProfileRequest request) {
        return withNewAccessToken(authService.updateProfile(userId(jwt), request.name()), sessionVersion(jwt));
    }

    /**
     * sessionVersion é a da sessão que fez a requisição, nunca a atual do banco: se um logout geral
     * ocorrer no meio, o novo JWT já nasce inválido.
     */
    private ResponseEntity<MeResponse> withNewAccessToken(User user, long sessionVersion) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.access(jwtService.issue(user, sessionVersion)).toString())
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

    /** Claim sempre presente: o SessionVersionValidator recusa JWT sem ele. */
    private static long sessionVersion(Jwt jwt) {
        Number version = jwt.getClaim(SessionVersionValidator.CLAIM);
        return version.longValue();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
