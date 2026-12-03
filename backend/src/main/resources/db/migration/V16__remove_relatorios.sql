-- =====================================================================================================
-- V16 — Remove os relatórios com IA (criados na V13).
--
-- O projeto não terá IA (decisão de 29/11/2026; docs/relatorios/14 na pasta de documentação). A V13 continua
-- como está: migrações aplicadas são imutáveis. O índice relatorio_usuario_idx sai junto com a tabela.
-- =====================================================================================================

DROP TABLE IF EXISTS conta.relatorio;
