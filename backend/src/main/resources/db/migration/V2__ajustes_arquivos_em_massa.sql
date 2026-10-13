-- =====================================================================================================
-- V2 — Ajustes para os arquivos em massa da Câmara (https://dadosabertos.camara.leg.br/arquivos)
--
-- Achados nos arquivos reais (2024) que a V1 não previa:
--   * deputadosHistorico: situação vazia em ~15 mil linhas e UF vazia em algumas.
--   * proposicoesTramitacoes: traz a DESCRIÇÃO do tipo de tramitação, não o código.
--   * orgaos, eventos, votacoes, frentes: campos úteis que a V1 não guardava.
-- =====================================================================================================

-- Id no fim de uma URI da API ('https://.../deputados/204554' -> 204554). Vazio ou não numérico -> null.
CREATE FUNCTION core.id_da_uri(uri text) RETURNS integer
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
AS $$ SELECT CASE WHEN split_part(rtrim(uri, '/'), '/', -1) ~ '^[0-9]+$'
                  THEN split_part(rtrim(uri, '/'), '/', -1)::integer END $$;

-- Histórico do deputado: nem toda mudança registra situação ou UF.
ALTER TABLE core.deputado_mandato ALTER COLUMN situacao DROP NOT NULL;
ALTER TABLE core.deputado_mandato ALTER COLUMN uf DROP NOT NULL;
-- Base da presença: em que períodos o deputado estava em exercício.
CREATE INDEX deputado_mandato_exercicio_idx ON core.deputado_mandato (deputado_id, inicio, fim)
    WHERE situacao = 'Exercício';

-- Primeira e última legislatura: filtra quem é da legislatura atual sem varrer o histórico.
ALTER TABLE core.deputado ADD COLUMN legislatura_inicial smallint;
ALTER TABLE core.deputado ADD COLUMN legislatura_final smallint;
CREATE INDEX deputado_legislatura_final_idx ON core.deputado (legislatura_final);

-- Tipo de tramitação: identificado pelo nome nas tramitações; o código só vem no último status.
ALTER TABLE core.tipo_tramitacao ALTER COLUMN cod_camara DROP NOT NULL;
ALTER TABLE core.tipo_tramitacao ADD CONSTRAINT tipo_tramitacao_nome_uk UNIQUE (nome);

-- Estado atual da proposição (copiado do último status).
ALTER TABLE core.proposicao ADD COLUMN relator_atual_id integer REFERENCES core.deputado (id);
ALTER TABLE core.proposicao ADD COLUMN regime text;
ALTER TABLE core.proposicao ADD COLUMN despacho_atual text;
CREATE INDEX proposicao_relator_idx ON core.proposicao (relator_atual_id) WHERE relator_atual_id IS NOT NULL;

ALTER TABLE core.orgao ADD COLUMN situacao text;                -- Instalada, Extinta...
ALTER TABLE core.orgao ADD COLUMN casa text;                    -- Câmara dos Deputados, Congresso Nacional
ALTER TABLE core.orgao ADD COLUMN sala text;
CREATE INDEX orgao_nome_trgm_idx ON core.orgao USING gin (core.normalizar(nome) gin_trgm_ops);

ALTER TABLE core.evento ADD COLUMN url_documento_pauta text;

-- Placar consolidado pela Câmara (inclui votações simbólicas com contagem registrada).
ALTER TABLE core.votacao ADD COLUMN votos_sim smallint;
ALTER TABLE core.votacao ADD COLUMN votos_nao smallint;
ALTER TABLE core.votacao ADD COLUMN votos_outros smallint;
CREATE INDEX votacao_nominal_idx ON core.votacao (legislatura_id, data) WHERE nominal;

ALTER TABLE core.frente ADD COLUMN data_criacao date;
ALTER TABLE core.frente ADD COLUMN telefone text;
CREATE INDEX frente_legislatura_idx ON core.frente (legislatura_id);

-- Partido mais recente por sigla (a mesma sigla já pertenceu a partidos diferentes).
CREATE INDEX partido_sigla_recente_idx ON core.partido (sigla, id_camara DESC);
