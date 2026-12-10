-- =====================================================================
-- V6 · Refresh tokens (S1-02)
-- Sessão = JWT de acesso (15 min, cookie impactar_token) + refresh (7 dias, cookie impactar_refresh).
-- Só o SHA-256 do refresh fica no banco. Cada uso rotaciona: o antigo é revogado e aponta
-- para o sucessor (replaced_by). Reuso de token revogado fora da janela de tolerância = roubo:
-- todas as sessões do usuário são revogadas.
-- =====================================================================

CREATE TABLE refresh_tokens (
    id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID         NOT NULL,
    token_hash   VARCHAR(64)  NOT NULL,
    expires_at   TIMESTAMPTZ  NOT NULL,
    revoked_at   TIMESTAMPTZ,
    replaced_by  UUID,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    user_agent   VARCHAR(255),

    CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash)
);

-- Sessões ativas do usuário (revokeAll)
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id) WHERE revoked_at IS NULL;
-- Limpeza diária de expirados
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at);
