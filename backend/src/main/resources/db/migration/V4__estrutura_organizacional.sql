-- =====================================================================
-- V4 · Estrutura organizacional (S1-07)
-- Diretorias de ensino -> escolas -> usuários.
-- Os dados reais chegam depois: usuários existentes ficam com school_id nulo.
-- =====================================================================

CREATE TABLE regional_directorates (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(150) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uq_regional_directorates_name UNIQUE (name)
);

CREATE TABLE schools (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    directorate_id  UUID         NOT NULL,
    name            VARCHAR(200) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT fk_schools_directorate
        FOREIGN KEY (directorate_id) REFERENCES regional_directorates (id) ON DELETE RESTRICT,
    -- também atende buscas por directorate_id (coluna líder do índice)
    CONSTRAINT uq_schools_name_directorate UNIQUE (directorate_id, name)
);

ALTER TABLE users
    ADD COLUMN school_id      UUID,
    ADD COLUMN functional_id  VARCHAR(30),
    ADD COLUMN last_login_at  TIMESTAMPTZ,
    ADD CONSTRAINT fk_users_school
        FOREIGN KEY (school_id) REFERENCES schools (id) ON DELETE SET NULL;

CREATE UNIQUE INDEX uq_users_functional_id ON users (functional_id) WHERE functional_id IS NOT NULL;
CREATE INDEX idx_users_school ON users (school_id);
