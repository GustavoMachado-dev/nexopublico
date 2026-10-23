-- =====================================================================================================
-- V13 — Relatórios com IA salvos na conta (docs/spec-contas-ia-infra.md, C4, 6.8).
--
-- O texto é gerado no navegador da pessoa, com a chave dela, e só chega aqui se ela pedir para salvar. A chave
-- de API nunca é enviada. Privados: nenhum link público. Teto por conta e por relatório em SalvarRelatorioUsecase.
-- =====================================================================================================

CREATE TABLE conta.relatorio (
    id              bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    titulo          text        NOT NULL,
    pedido          text        NOT NULL,
    recortes        jsonb       NOT NULL,           -- [{fonte, carga, sha256?}] dos dados enviados ao modelo
    modelo          text        NOT NULL,           -- modelo que respondeu
    esforco         text,
    versao_sistema  text        NOT NULL,           -- versão do prompt de sistema (frontend: lib/relatorio/sistema.ts)
    texto           text        NOT NULL,
    uso             jsonb,                          -- tokens de entrada, saída e cache, como o provedor informou
    criado_em       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX relatorio_usuario_idx ON conta.relatorio (usuario_id, criado_em DESC);
