-- =====================================================================
-- V14 · Versão de sessão: "Sair de todos os dispositivos" imediato
-- O JWT leva a versão (claim sv). Logout geral, troca/reset de senha e desativação somam 1:
-- todo JWT emitido antes deixa de valer na requisição seguinte.
-- =====================================================================

ALTER TABLE users
    ADD COLUMN session_version BIGINT NOT NULL DEFAULT 0;
