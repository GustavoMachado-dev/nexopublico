-- =====================================================================================================
-- V8 — Base para download: registro dos arquivos publicados.
--
-- Cada conjunto (metricas-deputados, despesas, votacoes, votos, orientacoes, proposicoes) tem um arquivo CSV
-- comprimido por ano, gerado ao fim das cargas que mudam os dados dele. O arquivo fica em disco
-- (nexopublico.exportacao.diretorio), fora do banco; aqui ficam o nome, o tamanho, o SHA-256 e as cargas de
-- origem. Só uma linha por conjunto e ano é a atual; as anteriores ficam como histórico das gerações.
-- =====================================================================================================

CREATE TABLE controle.exportacao (
    id          integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conjunto    text        NOT NULL,
    ano         smallint    NOT NULL,
    arquivo     text        NOT NULL,
    linhas      bigint      NOT NULL,
    bytes       bigint      NOT NULL,
    sha256      bytea       NOT NULL,
    cargas      integer[]   NOT NULL,
    gerada_em   timestamptz NOT NULL DEFAULT now(),
    atual       boolean     NOT NULL DEFAULT true
);

CREATE UNIQUE INDEX exportacao_atual_idx ON controle.exportacao (conjunto, ano) WHERE atual;
