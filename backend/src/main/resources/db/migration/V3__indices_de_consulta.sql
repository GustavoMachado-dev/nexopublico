-- =====================================================================================================
-- V3 — Índices para as consultas públicas, medidos com os dados reais de 2023 a 2026.
--
-- Filtrar proposições por tipo e ordenar por data com LIMIT fazia o planejador percorrer o índice de data
-- de todas as ~277 mil proposições (a maioria documentos acessórios: pareceres, emendas, redações) e
-- descartar dezenas de milhares de linhas. Com o tipo na frente do índice, a ordem já sai do índice.
-- =====================================================================================================

CREATE INDEX proposicao_tipo_apresentacao_idx ON core.proposicao (tipo_proposicao_id, data_apresentacao DESC);
CREATE INDEX proposicao_tipo_ultima_tramitacao_idx ON core.proposicao (tipo_proposicao_id, ultima_tramitacao_em);

-- Lista de proposições de um autor (perfil do deputado e filtro "autor").
CREATE INDEX autoria_deputado_proposicao_idx ON core.autoria (deputado_id, proposicao_id) WHERE deputado_id IS NOT NULL;
