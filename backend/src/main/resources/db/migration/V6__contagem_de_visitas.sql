-- =====================================================================================================
-- V6 — Contagem de visitas sem identificar visitantes.
--
-- Unidades de medida:
--   visita        um navegador distinto num dia (o mesmo navegador conta uma vez por dia, em qualquer página)
--   página vista  cada página servida pelo servidor
--
-- O navegador é reconhecido dentro do dia por SHA-256(sal do dia + IP + User-Agent). O sal é aleatório,
-- fica só na memória do backend e é trocado à meia-noite (horário de Brasília); o anterior é descartado.
-- Sem o sal, o hash não pode ser ligado a um IP nem a outro dia. Nenhum IP é gravado.
--
-- controle.visita_hash guarda só os hashes do dia corrente: os de dias anteriores são apagados na troca
-- do sal. leitura.visitas_dia guarda só as contagens.
-- =====================================================================================================

CREATE TABLE controle.visita_hash (
    dia  date  NOT NULL,
    hash bytea NOT NULL,
    PRIMARY KEY (dia, hash)
);

CREATE TABLE leitura.visitas_dia (
    dia      date    PRIMARY KEY,
    visitas  integer NOT NULL DEFAULT 0,
    paginas  integer NOT NULL DEFAULT 0
);
