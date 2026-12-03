-- =====================================================================================================
-- V17 — Remove os alertas por e-mail (criados na V12).
--
-- Seguir continua: as novidades dos itens seguidos aparecem no site, em "Itens seguidos" (decisão de
-- 29/11/2026; docs/relatorios/16 na pasta de documentação). Saem a frequência dos e-mails e a data da
-- última verificação do envio. As marcas de conta.seguimento ficam, sem uso por ora.
-- =====================================================================================================

ALTER TABLE conta.usuario
    DROP COLUMN IF EXISTS frequencia_alertas,
    DROP COLUMN IF EXISTS alertas_verificados_em;
