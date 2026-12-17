-- S4-05: log de auditoria das ações de administradores e instrutores. Só inclusão; apagado após 12 meses.
-- LGPD: nenhum nome ou e-mail é copiado. actor_id e target_user_id são só o id, sem chave estrangeira,
-- para o registro continuar existindo se o usuário for excluído. O nome é buscado em users ao exibir.
CREATE TABLE audit_logs (
    id              BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    actor_id        UUID          NOT NULL,
    actor_role      VARCHAR(20)   NOT NULL,     -- perfil no momento da ação
    action          VARCHAR(40)   NOT NULL,
    target_id       UUID,                       -- curso, aula, trilha, convite...
    target_label    VARCHAR(200),               -- título na época: o item pode ser excluído
    target_user_id  UUID,                       -- usuário afetado, se houver
    details         VARCHAR(500)
);

CREATE INDEX idx_audit_logs_created ON audit_logs (created_at DESC, id DESC);
