-- =====================================================================================================
-- V9 — Contas de usuário (docs/spec-contas-ia-infra.md, C1).
--
-- Dados pessoais mínimos: o e-mail e o hash da senha (Argon2id). Códigos de verificação, tokens de sessão e
-- senhas nunca são gravados em claro: códigos como HMAC-SHA-256 com segredo do servidor, tokens como SHA-256.
-- Esquema próprio, separado dos dados da Câmara: exportar ou excluir tudo de um usuário fica restrito a ele.
-- Os privilégios de nexopublico_app vêm dos ALTER DEFAULT PRIVILEGES de implantacao/postgres/01-papeis.sh.
--
-- Retenção (LimpezaContas): cadastro não confirmado e códigos, 24 h; sessões expiradas, 7 dias; tentativas
-- de senha, 1 dia; conta sem entrada há 12 meses recebe aviso e é excluída 30 dias depois.
-- =====================================================================================================

CREATE SCHEMA conta;

CREATE TABLE conta.usuario (
    id                   bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email                text        NOT NULL,
    senha_hash           text        NOT NULL,
    criado_em            timestamptz NOT NULL DEFAULT now(),
    ultima_entrada       timestamptz NOT NULL DEFAULT now(),
    senha_trocada_em     timestamptz NOT NULL DEFAULT now(),
    aviso_inatividade_em timestamptz
);
CREATE UNIQUE INDEX usuario_email_idx ON conta.usuario (lower(email));

-- Cadastro esperando o código: a conta só existe depois da confirmação.
CREATE TABLE conta.cadastro_pendente (
    email       text        PRIMARY KEY,             -- lower(email)
    email_exibicao text     NOT NULL,                -- como digitado (normalizado)
    senha_hash  text        NOT NULL,
    codigo_hash bytea       NOT NULL,
    tentativas  smallint    NOT NULL DEFAULT 0,
    expira_em   timestamptz NOT NULL
);

CREATE TABLE conta.codigo (
    id          bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    finalidade  text        NOT NULL CHECK (finalidade IN ('RECUPERACAO', 'TROCA_EMAIL', 'EXCLUSAO')),
    codigo_hash bytea       NOT NULL,
    dado        text,                                -- novo e-mail, na troca
    tentativas  smallint    NOT NULL DEFAULT 0,
    expira_em   timestamptz NOT NULL,
    usado_em    timestamptz
);
CREATE INDEX codigo_usuario_idx ON conta.codigo (usuario_id, finalidade);

CREATE TABLE conta.sessao (
    token_hash  bytea       PRIMARY KEY,
    usuario_id  bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    criada_em   timestamptz NOT NULL DEFAULT now(),
    expira_em   timestamptz NOT NULL,
    descricao   text                                 -- "Firefox em Linux", derivado do User-Agent na criação
);
CREATE INDEX sessao_usuario_idx ON conta.sessao (usuario_id);

CREATE TABLE conta.tentativa_senha (
    usuario_id  bigint      REFERENCES conta.usuario (id) ON DELETE CASCADE,  -- null: e-mail sem conta
    ip_chave    text        NOT NULL,                                          -- IPv4 ou /64 (EnderecoIp)
    em          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX tentativa_usuario_idx ON conta.tentativa_senha (usuario_id, em);
CREATE INDEX tentativa_ip_idx ON conta.tentativa_senha (ip_chave, em);

CREATE TABLE conta.envio_email (
    id          bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  bigint      REFERENCES conta.usuario (id) ON DELETE SET NULL,
    tipo        text        NOT NULL,
    enviado_em  timestamptz NOT NULL DEFAULT now(),
    situacao    text        NOT NULL CHECK (situacao IN ('ENVIADO', 'RECUSADO_TETO', 'FALHOU'))
);
CREATE INDEX envio_email_dia_idx ON conta.envio_email (enviado_em);
