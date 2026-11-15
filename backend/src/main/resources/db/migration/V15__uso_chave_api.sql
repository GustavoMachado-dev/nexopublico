-- =====================================================================================================
-- V15 — Uso diário de cada chave de API (página "Uso da conta").
--
-- Contagem de requisições por chave e por dia (UTC), acumulada em memória e descarregada em lote
-- (ContadorUsoChave). O total da conta é a soma das suas chaves. Apaga em cascata com a chave.
-- =====================================================================================================

CREATE TABLE conta.uso_chave_api (
    chave_id     bigint NOT NULL REFERENCES conta.chave_api (id) ON DELETE CASCADE,
    dia          date   NOT NULL,
    requisicoes  bigint NOT NULL DEFAULT 0,
    PRIMARY KEY (chave_id, dia)
);
