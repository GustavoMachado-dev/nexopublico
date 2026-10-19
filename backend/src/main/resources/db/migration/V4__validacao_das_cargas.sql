-- =====================================================================================================
-- V4 — Validação das cargas antes de gravar.
--
-- Uma carga pode ser RECUSADA (em vez de FALHOU) quando o arquivo da Câmara não tem o formato esperado
-- ou foge dos limites de sanidade. A recusa desfaz a transação: o banco continua com a última carga boa.
--   motivo: FORMATO  — faltam colunas que os scripts de carga usam
--           SANIDADE — arquivo vazio, encolheu demais ou teve linhas demais descartadas na conversão
-- colunas guarda o cabeçalho recebido, para comparar com a carga seguinte; aviso registra diferenças que
-- não impedem a carga (ex.: colunas novas no arquivo).
-- =====================================================================================================

ALTER TABLE controle.carga DROP CONSTRAINT carga_status_check;
ALTER TABLE controle.carga ADD CONSTRAINT carga_status_check
    CHECK (status IN ('EM_ANDAMENTO', 'CONCLUIDA', 'FALHOU', 'RECUSADA'));

ALTER TABLE controle.carga
    ADD COLUMN motivo  text CHECK (motivo IN ('FORMATO', 'SANIDADE')),
    ADD COLUMN colunas text[],
    ADD COLUMN aviso   text,
    ADD CONSTRAINT carga_motivo_recusa_check CHECK ((status = 'RECUSADA') = (motivo IS NOT NULL));
