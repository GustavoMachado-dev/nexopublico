-- =====================================================================================================
-- V5 — Verificação periódica da Câmara.
--
-- A cada poucos minutos o backend faz uma chamada leve à API de Dados Abertos e outra ao portal de arquivos
-- em massa, e registra o resultado aqui. O site nunca depende dessas chamadas para responder (os dados vêm
-- do banco); elas só alimentam o aviso de situação da fonte.
--   alvo:            API (api/v2) ou ARQUIVOS (portal dos arquivos em massa)
--   ok:              respondeu 200 no formato esperado
--   publicado_em:    Last-Modified do arquivo de referência (só ARQUIVOS): quando a Câmara o publicou
--   detalhe:         motivo da falha (status, tempo esgotado, formato inesperado)
-- Verificações com mais de 30 dias são apagadas pela própria rotina.
-- =====================================================================================================

CREATE TABLE controle.verificacao_fonte (
    id            bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    alvo          text        NOT NULL CHECK (alvo IN ('API', 'ARQUIVOS')),
    verificada_em timestamptz NOT NULL DEFAULT now(),
    ok            boolean     NOT NULL,
    status_http   smallint,
    latencia_ms   integer,
    publicado_em  timestamptz,
    detalhe       text
);

CREATE INDEX verificacao_fonte_alvo_idx ON controle.verificacao_fonte (alvo, verificada_em DESC);
