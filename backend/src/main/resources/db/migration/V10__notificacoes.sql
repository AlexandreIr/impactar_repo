-- =====================================================================
-- V10 · Central de notificações (S3-06)
-- Avisos dentro da plataforma (sino no cabeçalho). Não envia e-mail (D15).
-- Primeiros tipos: TRAIL_ASSIGNED (S3-01) e LESSON_ADDED (S3-05).
-- Avisos lidos há mais de 90 dias são apagados pelo job diário do NoticeService.
-- =====================================================================

CREATE TABLE notifications (
    id          UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID          NOT NULL,
    kind        VARCHAR(40)   NOT NULL,
    title       VARCHAR(200)  NOT NULL,
    body        VARCHAR(500),
    link        VARCHAR(300),
    read_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT fk_notifications_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

-- Lista do usuário, mais novos primeiro
CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);
-- Contador do sino
CREATE INDEX idx_notifications_user_unread  ON notifications (user_id) WHERE read_at IS NULL;
