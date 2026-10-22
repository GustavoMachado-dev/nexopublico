-- =====================================================================================================
-- V11 — Registro do aceite dos Termos de uso e da Política de privacidade (LGPD, art. 8º, §2º: o
-- controlador prova o consentimento). Guarda a versão aceita e o momento; quando a versão vigente muda
-- (PoliticaPrivacidade.VERSAO), o site pede um novo aceite. Contas anteriores ficam sem aceite e o
-- fazem na próxima entrada. Cadastros pendentes (vida de 10 minutos) são descartados.
-- =====================================================================================================

ALTER TABLE conta.usuario
    ADD COLUMN aceite_versao text,
    ADD COLUMN aceite_em     timestamptz;

DELETE FROM conta.cadastro_pendente;
ALTER TABLE conta.cadastro_pendente
    ADD COLUMN aceite_versao text        NOT NULL,
    ADD COLUMN aceite_em     timestamptz NOT NULL;
