package br.com.impactar.invite;

import java.time.Instant;
import java.util.UUID;

import br.com.impactar.organization.RegionalDirectorate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Convite de cadastro (D8, D10): geral ou de uma diretoria, permanente ou com validade. */
@Entity
@Table(name = "invite_links")
public class InviteLink {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "token_hash", nullable = false, updatable = false, length = 64)
    private String tokenHash;

    @Column(name = "label", nullable = false, updatable = false, length = 150)
    private String label;

    /** null = convite geral (qualquer escola). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "directorate_id", updatable = false)
    private RegionalDirectorate directorate;

    /** Sem "@" e em minúsculas. null = qualquer domínio. */
    @Column(name = "allowed_email_domain", updatable = false, length = 100)
    private String allowedEmailDomain;

    /** null = sem limite. */
    @Column(name = "max_uses", updatable = false)
    private Integer maxUses;

    /** Alterado só por InviteLinkRepository.claimUse (update atômico). */
    @Column(name = "used_count", nullable = false, updatable = false)
    private int usedCount;

    /** null = permanente. */
    @Column(name = "expires_at", updatable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InviteLink() {
        // JPA
    }

    public InviteLink(String tokenHash, String label, RegionalDirectorate directorate, String allowedEmailDomain,
                      Integer maxUses, Instant expiresAt, UUID createdBy, Instant createdAt) {
        this.tokenHash = tokenHash;
        this.label = label;
        this.directorate = directorate;
        this.allowedEmailDomain = allowedEmailDomain;
        this.maxUses = maxUses;
        this.expiresAt = expiresAt;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public InviteStatus status(Instant now) {
        if (revokedAt != null) {
            return InviteStatus.REVOGADO;
        }
        if (expiresAt != null && !now.isBefore(expiresAt)) {
            return InviteStatus.EXPIRADO;
        }
        if (maxUses != null && usedCount >= maxUses) {
            return InviteStatus.ESGOTADO;
        }
        return InviteStatus.ATIVO;
    }

    public boolean isUsable(Instant now) {
        return status(now) == InviteStatus.ATIVO;
    }

    /** Domínio exato: "escola.sp.gov.br" não aceita "x.escola.sp.gov.br". */
    public boolean acceptsEmail(String normalizedEmail) {
        return allowedEmailDomain == null || normalizedEmail.endsWith("@" + allowedEmailDomain);
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public String getLabel() {
        return label;
    }

    public RegionalDirectorate getDirectorate() {
        return directorate;
    }

    public String getAllowedEmailDomain() {
        return allowedEmailDomain;
    }

    public Integer getMaxUses() {
        return maxUses;
    }

    public int getUsedCount() {
        return usedCount;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
