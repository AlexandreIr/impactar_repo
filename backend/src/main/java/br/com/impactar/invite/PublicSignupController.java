package br.com.impactar.invite;

import java.util.List;

import br.com.impactar.invite.dto.ConfirmSignupRequest;
import br.com.impactar.invite.dto.ConfirmSignupResponse;
import br.com.impactar.invite.dto.PublicInviteResponse;
import br.com.impactar.invite.dto.SignupForm;
import br.com.impactar.organization.SchoolRef;
import br.com.impactar.ratelimit.RateLimitProperties;
import br.com.impactar.ratelimit.RateLimiter;
import br.com.impactar.user.User;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Públicos (sem login), com limite por IP no RateLimitFilter:
 * GET  /api/public/invites/{token}                  -> dados do convite ou 404 genérico
 * GET  /api/public/invites/{token}/schools?search=  -> escolas permitidas (até 20)
 * POST /api/public/invites/{token}/signup           -> 202 sempre igual (não revela quem tem conta)
 * POST /api/public/signup/confirm                   -> cria a conta; link inválido = 400 genérico
 */
@RestController
@RequestMapping("/public")
public class PublicSignupController {

    private final InviteService inviteService;
    private final SignupService signupService;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimits;

    public PublicSignupController(InviteService inviteService,
                                  SignupService signupService,
                                  RateLimiter rateLimiter,
                                  RateLimitProperties rateLimits) {
        this.inviteService = inviteService;
        this.signupService = signupService;
        this.rateLimiter = rateLimiter;
        this.rateLimits = rateLimits;
    }

    @GetMapping("/invites/{token}")
    public PublicInviteResponse invite(@PathVariable("token") String token) {
        return PublicInviteResponse.from(inviteService.findUsable(token));
    }

    @GetMapping("/invites/{token}/schools")
    public List<SchoolRef> schools(@PathVariable("token") String token,
                                   @RequestParam(name = "search", defaultValue = "") String search) {
        return inviteService.searchSchools(token, search);
    }

    @PostMapping("/invites/{token}/signup")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void signup(@PathVariable("token") String token, @Valid @RequestBody SignupForm form) {
        // Por e-mail, exista ou não a conta: ninguém enche a caixa de outra pessoa
        rateLimiter.consume("signup-email", User.normalizeEmail(form.email()), rateLimits.signupPerEmail());
        signupService.signup(token, form);
    }

    @PostMapping("/signup/confirm")
    public ConfirmSignupResponse confirm(@Valid @RequestBody ConfirmSignupRequest request) {
        return signupService.confirm(request.token());
    }
}
