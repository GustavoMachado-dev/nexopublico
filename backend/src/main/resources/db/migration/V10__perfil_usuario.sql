-- =====================================================================================================
-- V10 — Perfil da conta: nome completo, data de nascimento, UF e perfil de uso, pedidos no cadastro.
--
-- Finalidade (informada no cadastro e em /privacidade): métricas agregadas de quem usa os dados (por UF, faixa
-- etária e perfil), publicadas só em totais com limiar mínimo.
-- Nulos em conta.usuario só para contas criadas antes desta migração: o site pede o perfil na próxima visita.
-- Cadastros pendentes (vida de 10 minutos) são descartados para que as colunas novas sejam obrigatórias.
-- =====================================================================================================

ALTER TABLE conta.usuario
    ADD COLUMN nome       text,
    ADD COLUMN nascimento date,
    ADD COLUMN uf         char(2),
    ADD COLUMN perfil     text CHECK (perfil IN ('ESTUDANTE', 'PESQUISADOR', 'PROFESSOR', 'JORNALISTA',
                                                 'SERVIDOR_PUBLICO', 'CIDADAO', 'OUTRO'));

DELETE FROM conta.cadastro_pendente;
ALTER TABLE conta.cadastro_pendente
    ADD COLUMN nome       text    NOT NULL,
    ADD COLUMN nascimento date    NOT NULL,
    ADD COLUMN uf         char(2) NOT NULL,
    ADD COLUMN perfil     text    NOT NULL;
