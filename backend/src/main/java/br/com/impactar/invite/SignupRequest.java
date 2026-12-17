package br.com.impactar.invite;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Cadastro aguardando a confirmação do e-mail (D9). Apagado ao confirmar ou depois de expirar. */
@Entity
@Table(name = "signup_requests")
public class SignupRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "invite_id", nullable = false, updatable = false)
    private UUID inviteId;

    @Column(name = "name", nullable = false, updatable = false, length = 150)
    private String name;

    @Column(name = "email", nullable = false, updatable = false, length = 255)
    private String email;

    @Column(name = "functional_id", updatable = false, length = 30)
    private String functionalId;

    @Column(name = "school_id", updatable = false)
    private UUID schoolId;

    @Column(name = "password_hash", nullable = false, updatable = false, length = 100)
    private String passwordHash;

    /** Trocado a cada envio do e-mail (SignupMailer): vale o link do último recebido. */
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SignupRequest() {
        // JPA
    }

    public SignupRequest(UUID inviteId, String name, String email, String functionalId, UUID schoolId,
                         String passwordHash, String tokenHash, Instant createdAt, Instant expiresAt) {
        this.inviteId = inviteId;
        this.name = name;
        this.email = email;
        this.functionalId = functionalId;
        this.schoolId = schoolId;
        this.passwordHash = passwordHash;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    /** Link novo, com o prazo contado a partir do envio. */
    public void renewToken(String tokenHash, Instant expiresAt) {
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getInviteId() {
        return inviteId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getFunctionalId() {
        return functionalId;
    }

    public UUID getSchoolId() {
        return schoolId;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
