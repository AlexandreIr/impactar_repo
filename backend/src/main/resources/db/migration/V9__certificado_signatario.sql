-- =====================================================================
-- V9 · Signatário do certificado (S2-01)
-- Nome e cargo de quem assina, configuráveis no curso e na trilha.
-- O certificado guarda uma cópia na emissão (snapshot): trocar o signatário
-- depois não altera certificados já emitidos.
-- Vazio = certificado sem linha de assinatura.
-- =====================================================================

ALTER TABLE courses      ADD COLUMN signer_name VARCHAR(150), ADD COLUMN signer_role VARCHAR(150);
ALTER TABLE trails       ADD COLUMN signer_name VARCHAR(150), ADD COLUMN signer_role VARCHAR(150);
ALTER TABLE certificates ADD COLUMN signer_name VARCHAR(150), ADD COLUMN signer_role VARCHAR(150);
