package br.com.impactar.auth.reset;

import br.com.impactar.auth.reset.dto.ForgotPasswordRequest;
import br.com.impactar.auth.reset.dto.ResetPasswordRequest;
import br.com.impactar.auth.reset.dto.ValidateResetTokenRequest;
import br.com.impactar.ratelimit.RateLimitProperties;
import br.com.impactar.ratelimit.RateLimiter;
import br.com.impactar.user.User;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Públicos (sem login):
 * POST /api/auth/forgot-password        { email }               -> 204 sempre
 * POST /api/auth/reset-password/validate { token }              -> 204 ou 400
 * POST /api/auth/reset-password         { token, newPassword }  -> 204 ou 400
 *
 * Limites (S1-08): por IP no RateLimitFilter; por e-mail aqui. Excedeu: 429 + Retry-After.
 */
@RestController
@RequestMapping("/auth")
public class PasswordResetController {

    private final PasswordResetService service;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimits;

    public PasswordResetController(PasswordResetService service,
                                   RateLimiter rateLimiter,
                                   RateLimitProperties rateLimits) {
        this.service = service;
        this.rateLimiter = rateLimiter;
        this.rateLimits = rateLimits;
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        // 3 pedidos por e-mail por hora, exista ou não a conta (o 429 não revela cadastros)
        String email = User.normalizeEmail(request.email());
        rateLimiter.consume("forgot-email", email, rateLimits.forgotPasswordPerEmail());
        service.requestReset(email);
    }

    @PostMapping("/reset-password/validate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void validate(@Valid @RequestBody ValidateResetTokenRequest request) {
        service.validate(request.token());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        service.resetPassword(request.token(), request.newPassword());
    }
}
