-- =====================================================================
-- V11 · Atribuição de trilha pelo admin (S3-01)
-- A atribuição fica na própria matrícula da trilha:
--   assigned_at preenchido = atribuída pelo admin (aparece na aba "Atribuições");
--   mandatory + due_date   = obrigatória, com prazo opcional.
-- Remover a atribuição limpa estas colunas; matrícula e progresso continuam.
-- =====================================================================

ALTER TABLE trail_enrollments
    ADD COLUMN mandatory    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN due_date     DATE,
    ADD COLUMN assigned_by  UUID,
    ADD COLUMN assigned_at  TIMESTAMPTZ,
    ADD CONSTRAINT fk_trail_enrollments_assigned_by
        FOREIGN KEY (assigned_by) REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT ck_trail_enrollments_due_mandatory
        CHECK (due_date IS NULL OR mandatory);

CREATE INDEX idx_trail_enrollments_mandatory ON trail_enrollments (trail_id) WHERE mandatory;
