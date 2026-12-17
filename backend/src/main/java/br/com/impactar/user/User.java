package br.com.impactar.user;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import br.com.impactar.organization.School;
import br.com.impactar.shared.BaseEntity;
import br.com.impactar.shared.Text;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = true;

    @Column(nullable = false)
    private boolean active = true;

    /**
     * Escola (opcional até a carga dos dados). LAZY: telas que exibem o nome
     * carregam via @EntityGraph (UserRepository) ou dentro da transação.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "school_id")
    private School school;

    /** Registro funcional (RS/RG funcional da SEDUC). Único quando preenchido. */
    @Column(name = "functional_id", length = 30)
    private String functionalId;

    /** Convite de origem (S3-04); null = criado pelo admin ou por importação. */
    @Column(name = "invite_id")
    private UUID inviteId;

    /** Gravado via UserRepository.updateLastLoginAt (não altera updated_at). */
    @Column(name = "last_login_at", insertable = false, updatable = false)
    private Instant lastLoginAt;

    /**
     * Versão de sessão (claim sv do JWT). Só muda via UserRepository.incrementSessionVersion:
     * salvar o usuário nunca sobrescreve um logout geral simultâneo.
     */
    @Column(name = "session_version", insertable = false, updatable = false)
    private long sessionVersion;

    protected User() {
        // JPA
    }

    public User(String name, String email, String passwordHash, Role role) {
        this.name = name;
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Troca feita pelo próprio usuário: libera o acesso. */
    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.mustChangePassword = false;
    }

    /** Senha provisória definida pela administração: força nova troca. */
    public void resetPassword(String temporaryPasswordHash) {
        this.passwordHash = temporaryPasswordHash;
        this.mustChangePassword = true;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = normalizeEmail(email);
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public School getSchool() {
        return school;
    }

    public void setSchool(School school) {
        this.school = school;
    }

    /** Nome da escola ou null. Exige a escola carregada (transação aberta ou @EntityGraph). */
    public String getSchoolName() {
        return school == null ? null : school.getName();
    }

    /** Nome da diretoria de ensino ou null. */
    public String getDirectorateName() {
        return school == null ? null : school.getDirectorate().getName();
    }

    public String getFunctionalId() {
        return functionalId;
    }

    public void setFunctionalId(String functionalId) {
        this.functionalId = Text.trimToNull(functionalId);
    }

    public UUID getInviteId() {
        return inviteId;
    }

    public void setInviteId(UUID inviteId) {
        this.inviteId = inviteId;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public long getSessionVersion() {
        return sessionVersion;
    }
}
