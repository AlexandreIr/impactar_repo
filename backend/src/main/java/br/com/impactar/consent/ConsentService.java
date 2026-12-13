package br.com.impactar.consent;

import java.time.Clock;
import java.util.UUID;

import br.com.impactar.shared.ApiException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consentimento LGPD (S2-04). O usuário precisa aceitar a versão vigente do termo
 * antes de qualquer uso da plataforma (claim "tc" no JWT, ver JwtService e SecurityConfig).
 */
@Service
public class ConsentService {

    static final String OUTDATED_TERMS = "O termo de uso foi atualizado. Recarregue a página e leia a nova versão.";

    private final UserConsentRepository repository;
    private final TermsProperties properties;
    private final Clock clock;

    public ConsentService(UserConsentRepository repository, TermsProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    public String currentVersion() {
        return properties.version();
    }

    @Transactional(readOnly = true)
    public boolean hasAcceptedCurrent(UUID userId) {
        return repository.existsByUserIdAndTermsVersion(userId, currentVersion());
    }

    /**
     * Registra o aceite da versão vigente. Versão diferente (tela aberta antes de uma troca do termo) = 409.
     * Aceite repetido da mesma versão é ignorado (idempotente: duplo clique, duas abas).
     */
    @Transactional
    public void accept(UUID userId, String version, String userAgent) {
        if (version == null || !currentVersion().equals(version.trim())) {
            throw ApiException.conflict(OUTDATED_TERMS);
        }
        if (repository.existsByUserIdAndTermsVersion(userId, currentVersion())) {
            return;
        }
        repository.save(new UserConsent(userId, currentVersion(), clock.instant(), userAgent));
    }
}
