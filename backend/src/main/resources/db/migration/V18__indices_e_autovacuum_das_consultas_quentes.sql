-- =====================================================================================================
-- V18 — Índices das consultas que mais pesavam no banco e autovacuum mais cedo nas tabelas das cargas.
--
-- Medido com EXPLAIN (ANALYZE, BUFFERS) sobre os dados reais (docs/relatorios/22 na pasta de documentação):
--   * detalhe da proposição: a contagem de apensadas percorria as 798 mil proposições (744 ms, 624 MB lidos);
--     com o índice parcial, 1,8 ms no pior caso (3.214 apensadas);
--   * "movimentadas recentemente" (home): a ordem ultima_tramitacao_em DESC NULLS LAST não usa um índice
--     ascendente (de trás para frente ele entrega DESC NULLS FIRST); 439 ms sem o índice, 0,13 ms com ele.
--
-- Autovacuum: as cargas diárias atualizam e inserem uma fração pequena de tabelas grandes. Com os fatores
-- padrão (20% de linhas mortas, 10% para o ANALYZE), o VACUUM demora a passar, o mapa de visibilidade fica
-- incompleto (62% das páginas de core.proposicao) e as consultas "index-only" voltam à tabela. Os fatores
-- abaixo fazem o autovacuum agir depois de uma carga típica, sem mudar nada na aplicação.
-- =====================================================================================================

CREATE INDEX IF NOT EXISTS proposicao_principal_idx
    ON core.proposicao (proposicao_principal_id)
    WHERE proposicao_principal_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS proposicao_ultima_tramitacao_desc_idx
    ON core.proposicao (ultima_tramitacao_em DESC NULLS LAST, id DESC);

ALTER TABLE core.proposicao SET (
    autovacuum_vacuum_scale_factor = 0.02,
    autovacuum_vacuum_insert_scale_factor = 0.02,
    autovacuum_analyze_scale_factor = 0.01
);

ALTER TABLE core.tramitacao SET (
    autovacuum_vacuum_scale_factor = 0.02,
    autovacuum_vacuum_insert_scale_factor = 0.02,
    autovacuum_analyze_scale_factor = 0.01
);

ALTER TABLE core.autoria SET (
    autovacuum_vacuum_scale_factor = 0.02,
    autovacuum_vacuum_insert_scale_factor = 0.02,
    autovacuum_analyze_scale_factor = 0.01
);
