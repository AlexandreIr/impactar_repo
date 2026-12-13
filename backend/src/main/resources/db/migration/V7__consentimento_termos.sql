-- =====================================================================
-- V7 · Consentimento do termo de uso e privacidade (S2-04, LGPD)
-- Um registro por usuário e versão do termo. O histórico nunca é apagado
-- pela aplicação: é a prova do consentimento (data, versão e navegador).
-- Versão atual: app.terms.version (TERMS_VERSION). Mudou a versão, todos aceitam de novo.
-- =====================================================================

CREATE TABLE user_consents (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL,
    terms_version  VARCHAR(20)  NOT NULL,
    accepted_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    user_agent     VARCHAR(255),

    CONSTRAINT fk_user_consents_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_user_consents_user_version UNIQUE (user_id, terms_version)
);
