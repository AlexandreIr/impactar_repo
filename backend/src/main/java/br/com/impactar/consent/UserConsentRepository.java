package br.com.impactar.consent;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserConsentRepository extends JpaRepository<UserConsent, UUID> {

    /** Coberto pelo índice da constraint uq_user_consents_user_version. */
    boolean existsByUserIdAndTermsVersion(UUID userId, String termsVersion);
}
