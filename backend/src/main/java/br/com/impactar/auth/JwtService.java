package br.com.impactar.auth;

import java.time.Instant;

import br.com.impactar.auth.session.SessionVersionValidator;
import br.com.impactar.config.JwtProperties;
import br.com.impactar.consent.ConsentService;
import br.com.impactar.user.User;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Claims:
 *   sub  = id do usuário
 *   role = ADMIN | INSTRUCTOR | STUDENT
 *   name = nome (exibição no front)
 *   mcp  = must change password
 *   tc   = terms consent pending (termo de uso da versão vigente ainda não aceito)
 *   sv   = versão de sessão (conferida a cada requisição pelo SessionVersionValidator)
 */
@Service
public class JwtService {

    private static final String ISSUER = "impactar-api";

    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;
    private final ConsentService consentService;

    public JwtService(JwtEncoder jwtEncoder, JwtProperties properties, ConsentService consentService) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.consentService = consentService;
    }

    /** Sessão nova ou renovada: usa a versão lida junto com o usuário. */
    public String issue(User user) {
        return issue(user, user.getSessionVersion());
    }

    /** Reemissão dentro de uma sessão existente, com a versão de sessão dela. */
    public String issue(User user, long sessionVersion) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plus(properties.expiration()))
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .claim("name", user.getName())
                .claim("mcp", user.isMustChangePassword())
                .claim("tc", !consentService.hasAcceptedCurrent(user.getId()))
                .claim(SessionVersionValidator.CLAIM, sessionVersion)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
