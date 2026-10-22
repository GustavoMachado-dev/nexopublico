-- =====================================================================================================
-- V12 — Alertas por e-mail (docs/spec-contas-ia-infra.md, C2).
--
-- O que cada conta segue e até onde já foi avisada. As cargas regravam carga_id a cada recarga do ano, por
-- isso a novidade não é detectada pela carga: é detectada pelo identificador interno, que só cresce quando a
-- linha aparece pela primeira vez (votação, proposição) ou pela sequência da tramitação. As marcas começam no
-- máximo existente quando a pessoa passa a seguir o item; só avançam depois do envio confirmado.
-- =====================================================================================================

CREATE TABLE conta.seguimento (
    usuario_id        bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    tipo              text        NOT NULL CHECK (tipo IN ('DEPUTADO', 'PROPOSICAO', 'TEMA', 'PLENARIO')),
    alvo              text        NOT NULL,          -- id da Câmara (deputado, proposição, tema); '' no Plenário
    criado_em         timestamptz NOT NULL DEFAULT now(),
    marca_votacao     integer     NOT NULL DEFAULT 0, -- core.votacao.id já avisado
    marca_proposicao  integer     NOT NULL DEFAULT 0, -- core.proposicao.id já avisado
    marca_tramitacao  integer     NOT NULL DEFAULT 0, -- core.tramitacao.sequencia já avisada (proposição seguida)
    PRIMARY KEY (usuario_id, tipo, alvo)
);

ALTER TABLE conta.usuario
    ADD COLUMN frequencia_alertas text NOT NULL DEFAULT 'DIARIA'
        CHECK (frequencia_alertas IN ('DIARIA', 'SEMANAL', 'NENHUMA')),
    ADD COLUMN alertas_verificados_em timestamptz;   -- última verificação com envio ou sem novidade
