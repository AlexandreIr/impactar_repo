package br.com.impactar.auth;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import br.com.impactar.auth.session.RefreshTokenService;
import br.com.impactar.shared.ApiException;
import br.com.impactar.user.User;
import br.com.impactar.user.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** Senha trocada e a versão de sessão para o novo JWT deste dispositivo. */
    public record PasswordChange(User user, long sessionVersion) {
    }

    private static final String INVALID_CREDENTIALS = "E-mail ou senha inválidos.";
    private static final String INVALID_SESSION = "Sessão inválida. Faça login novamente.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;

    /** Hash fictício: e-mail inexistente leva o mesmo tempo que senha errada (evita enumeração). */
    private final String dummyHash;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       RefreshTokenService refreshTokenService,
                       Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("impactar-timing-dummy-password");
    }

    /** Login com sucesso registra last_login_at. Falhas não gravam nada. */
    @Transactional
    public User authenticate(String email, String rawPassword) {
        Optional<User> found = userRepository.findByEmail(User.normalizeEmail(email));
        if (found.isEmpty()) {
            passwordEncoder.matches(rawPassword, dummyHash);
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }

        User user = found.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash()) || !user.isActive()) {
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }
        userRepository.updateLastLoginAt(user.getId(), clock.instant());
        return user;
    }

    @Transactional(readOnly = true)
    public User getActiveUser(UUID userId) {
        return userRepository.findWithSchoolById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> ApiException.unauthorized(INVALID_SESSION));
    }

    /**
     * Troca feita pelo próprio usuário. Derruba as outras sessões e mantém a atual
     * (identificada pelo refresh do cookie; sem ele, derruba todas).
     */
    @Transactional
    public PasswordChange changePassword(UUID userId, String currentPassword, String newPassword, String currentRefreshToken) {
        User user = getActiveUser(userId);

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("Senha atual incorreta.");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("A nova senha deve ser diferente da atual.");
        }

        user.changePassword(passwordEncoder.encode(newPassword));
        long sessionVersion = refreshTokenService.revokeAllExcept(user.getId(), currentRefreshToken);
        return new PasswordChange(user, sessionVersion);
    }

    @Transactional
    public User updateProfile(UUID userId, String name) {
        User user = getActiveUser(userId);
        user.setName(name.trim());
        return user;
    }
}
