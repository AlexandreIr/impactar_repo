package br.com.impactar.consent;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Aceite de uma versão do termo. Imutável: é a prova do consentimento. */
@Entity
@Table(name = "user_consents")
public class UserConsent {

    static final int MAX_USER_AGENT = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "terms_version", nullable = false, updatable = false, length = 20)
    private String termsVersion;

    @Column(name = "accepted_at", nullable = false, updatable = false)
    private Instant acceptedAt;

    @Column(name = "user_agent", length = MAX_USER_AGENT, updatable = false)
    private String userAgent;

    protected UserConsent() {
        // JPA
    }

    public UserConsent(UUID userId, String termsVersion, Instant acceptedAt, String userAgent) {
        this.userId = userId;
        this.termsVersion = termsVersion;
        this.acceptedAt = acceptedAt;
        this.userAgent = userAgent == null || userAgent.length() <= MAX_USER_AGENT
                ? userAgent
                : userAgent.substring(0, MAX_USER_AGENT);
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTermsVersion() {
        return termsVersion;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public String getUserAgent() {
        return userAgent;
    }
}
