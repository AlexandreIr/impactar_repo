-- S5-02: pedidos de exclusão de dados do titular (LGPD). Só cria a tabela: nenhum dado existente é alterado.
-- Só o titular pede (D6); o admin efetiva (D8). A anonimização roda pela aplicação, na efetivação.
CREATE TABLE data_deletion_requests (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID         NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    requested_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resolved_at   TIMESTAMPTZ,
    resolved_by   UUID,                     -- admin que efetivou; só o id, sem chave estrangeira

    CONSTRAINT fk_data_deletion_requests_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_data_deletion_requests_status
        CHECK (status IN ('PENDING', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_data_deletion_requests_resolved
        CHECK ((status = 'PENDING') = (resolved_at IS NULL))
);

-- Um pedido aberto por titular; e no máximo uma anonimização
CREATE UNIQUE INDEX uq_data_deletion_requests_pending
    ON data_deletion_requests (user_id) WHERE status = 'PENDING';
CREATE UNIQUE INDEX uq_data_deletion_requests_completed
    ON data_deletion_requests (user_id) WHERE status = 'COMPLETED';
CREATE INDEX idx_data_deletion_requests_status ON data_deletion_requests (status, requested_at);
