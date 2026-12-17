package br.com.impactar.auth.session;

import java.util.UUID;

import br.com.impactar.user.UserRepository;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Roda em toda requisição autenticada (JwtDecoder): recusa com 401 o JWT de uma versão de sessão
 * antiga ou de usuário desativado/removido. Custo: uma consulta por chave primária.
 *
 * JWT sem o claim sv (emitido antes desta versão) é recusado; o front renova com o refresh.
 */
@Component
public class SessionVersionValidator implements OAuth2TokenValidator<Jwt> {

    /** Claim com a versão de sessão do usuário na emissão do JWT. */
    public static final String CLAIM = "sv";

    private static final OAuth2Error REVOKED =
            new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "Session revoked", null);

    private final UserRepository userRepository;

    public SessionVersionValidator(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        return isCurrent(jwt) ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(REVOKED);
    }

    public boolean isCurrent(Jwt jwt) {
        Object version = jwt.getClaim(CLAIM);
        if (!(version instanceof Number number) || jwt.getSubject() == null) {
            return false;
        }
        return userRepository.findActiveSessionVersion(UUID.fromString(jwt.getSubject()))
                .filter(current -> current == number.longValue())
                .isPresent();
    }
}
