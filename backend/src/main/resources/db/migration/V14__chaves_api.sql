-- =====================================================================================================
-- V14 — Chave de API pessoal (docs/spec-contas-ia-infra.md, C3).
--
-- A chave aparece uma vez, na criação; aqui fica só o SHA-256 dela e um prefixo para a pessoa reconhecer na
-- lista. Uma chave revogada continua registrada (revogada_em) até a conta ser excluída.
-- =====================================================================================================

CREATE TABLE conta.chave_api (
    id           bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id   bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    nome         text        NOT NULL,
    prefixo      text        NOT NULL,              -- "nx_AbCd1234": início da chave, para identificá-la
    hash         bytea       NOT NULL UNIQUE,       -- SHA-256 da chave inteira
    criada_em    timestamptz NOT NULL DEFAULT now(),
    ultimo_uso   timestamptz,                       -- atualizado no máximo uma vez por minuto
    revogada_em  timestamptz
);
CREATE INDEX chave_api_usuario_idx ON conta.chave_api (usuario_id);
