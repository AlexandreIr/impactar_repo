package br.com.impactar.notice;

import java.time.Instant;
import java.util.UUID;

import br.com.impactar.shared.Text;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Aviso exibido no sino do cabeçalho. Um registro por destinatário. */
@Entity
@Table(name = "notifications")
public class Notice {

    static final int MAX_TITLE = 200;
    static final int MAX_BODY = 500;
    static final int MAX_LINK = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false, length = 40)
    private NoticeKind kind;

    @Column(name = "title", nullable = false, updatable = false, length = MAX_TITLE)
    private String title;

    @Column(name = "body", updatable = false, length = MAX_BODY)
    private String body;

    @Column(name = "link", updatable = false, length = MAX_LINK)
    private String link;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Notice() {
        // JPA
    }

    /**
     * Título e texto longos são cortados com "…" (nomes de curso e aula podem passar do limite).
     *
     * @param link caminho interno do front (ex.: /trilhas/{id}) ou null
     */
    public Notice(UUID userId, NoticeKind kind, String title, String body, String link, Instant createdAt) {
        this.userId = userId;
        this.kind = kind;
        this.title = truncate(title.trim(), MAX_TITLE);
        this.body = truncate(Text.trimToNull(body), MAX_BODY);
        this.link = internalPath(link);
        this.createdAt = createdAt;
    }

    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    /** Só caminhos do próprio front: um aviso nunca leva para outro site. */
    private static String internalPath(String link) {
        if (link == null) {
            return null;
        }
        if (!link.startsWith("/") || link.startsWith("//") || link.length() > MAX_LINK) {
            throw new IllegalArgumentException("Link de aviso precisa ser um caminho interno de até "
                    + MAX_LINK + " caracteres");
        }
        return link;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public NoticeKind getKind() {
        return kind;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public String getLink() {
        return link;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
