-- =====================================================================
-- V13 · Links de convite e cadastro de professores (S3-04)
-- Só o SHA-256 dos tokens fica no banco (convite e confirmação de e-mail).
-- O uso do convite é contado na confirmação do e-mail, não no envio do formulário.
-- =====================================================================

CREATE TABLE invite_links (
    id                    UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    token_hash            VARCHAR(64)   NOT NULL,
    label                 VARCHAR(150)  NOT NULL,
    directorate_id        UUID,                     -- NULL = convite geral
    allowed_email_domain  VARCHAR(100),
    max_uses              INTEGER,                  -- NULL = sem limite
    used_count            INTEGER       NOT NULL DEFAULT 0,
    expires_at            TIMESTAMPTZ,              -- NULL = permanente
    revoked_at            TIMESTAMPTZ,
    created_by            UUID,
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT uq_invite_links_token UNIQUE (token_hash),
    CONSTRAINT fk_invite_links_directorate
        FOREIGN KEY (directorate_id) REFERENCES regional_directorates (id) ON DELETE RESTRICT,
    CONSTRAINT fk_invite_links_created_by
        FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_invite_links_uses
        CHECK (used_count >= 0 AND (max_uses IS NULL OR (max_uses >= 1 AND used_count <= max_uses)))
);

-- Cadastro aguardando a confirmação do e-mail: a conta só nasce em users depois do clique
CREATE TABLE signup_requests (
    id             UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    invite_id      UUID          NOT NULL,
    name           VARCHAR(150)  NOT NULL,
    email          VARCHAR(255)  NOT NULL,
    functional_id  VARCHAR(30),
    school_id      UUID,
    password_hash  VARCHAR(100)  NOT NULL,
    token_hash     VARCHAR(64)   NOT NULL,
    expires_at     TIMESTAMPTZ   NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT uq_signup_requests_token UNIQUE (token_hash),
    CONSTRAINT fk_signup_requests_invite
        FOREIGN KEY (invite_id) REFERENCES invite_links (id) ON DELETE CASCADE,
    CONSTRAINT fk_signup_requests_school
        FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE SET NULL
);

CREATE INDEX idx_signup_requests_expires ON signup_requests (expires_at);
-- Novo cadastro com o mesmo e-mail substitui o anterior
CREATE INDEX idx_signup_requests_email   ON signup_requests (email);

ALTER TABLE users
    ADD COLUMN invite_id UUID,
    ADD CONSTRAINT fk_users_invite
        FOREIGN KEY (invite_id) REFERENCES invite_links (id) ON DELETE SET NULL;
