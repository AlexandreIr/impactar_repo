-- =====================================================================
-- V5 · Fila de e-mails (S1-09)
-- Todo e-mail entra aqui; o job EmailOutboxProcessor envia em lotes,
-- respeitando prioridade e a cota diária do Brevo.
--
-- kind + ref_id: e-mails gerados na hora do envio (certificado em PDF,
-- credenciais com senha provisória). Nenhuma senha fica guardada aqui.
-- html_body/text_body: só para e-mails com corpo pronto (link de reset);
-- viram NULL ao sair da fila (SENT, FAILED ou CANCELLED).
-- =====================================================================

CREATE TABLE email_outbox (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    kind            VARCHAR(30)  NOT NULL,
    ref_id          UUID,
    to_email        VARCHAR(255) NOT NULL,
    subject         VARCHAR(255) NOT NULL,
    html_body       TEXT,
    text_body       TEXT,
    priority        SMALLINT     NOT NULL DEFAULT 5,
    status          VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    attempts        SMALLINT     NOT NULL DEFAULT 0,
    last_error      VARCHAR(500),
    scheduled_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    claimed_at      TIMESTAMPTZ,
    sent_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_email_outbox_status
        CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED', 'CANCELLED')),
    CONSTRAINT ck_email_outbox_priority CHECK (priority BETWEEN 1 AND 9)
);

-- Próximos da fila
CREATE INDEX idx_email_outbox_queue ON email_outbox (priority, scheduled_at) WHERE status = 'PENDING';
-- Cota do dia
CREATE INDEX idx_email_outbox_sent  ON email_outbox (sent_at) WHERE status = 'SENT';
-- Cancelar credenciais pendentes de um usuário
CREATE INDEX idx_email_outbox_ref   ON email_outbox (ref_id) WHERE status = 'PENDING';
