-- =====================================================================================================
-- V7 — Origem das visitas e acessos a arquivos que não são páginas.
--
-- Unidades de medida:
--   visita com origem X   visita (navegador distinto num dia, ver V6) cuja primeira página do dia chegou com
--                         o cabeçalho Referer de X. X é o host normalizado (ver core/rule/OrigemVisita).
--                         '' = direta ou desconhecida (sem Referer utilizável); '*' = outras (acima do teto).
--   tipo                  'pagina' (páginas do site) ou 'incorporado' (gráficos exibidos em outro site).
--   requisição            cada pedido de um arquivo: imagem de prévia, sitemap, feed ou download da base.
--
-- Teto: até 500 origens distintas por dia e tipo; acima disso, a visita conta em '*'. O Referer vem do
-- cliente, e sem teto um laço de valores aleatórios criaria uma linha por requisição. Os detalhes dos acessos
-- a arquivos vêm de conjuntos finitos (core/rule/AcessoArquivo).
--
-- Nenhum IP é gravado. A origem é publicada em /api/sobre/visitas só a partir de 5 visitas no período.
-- =====================================================================================================

CREATE TABLE leitura.origens_dia (
    dia      date     NOT NULL,
    tipo     text     NOT NULL CHECK (tipo IN ('pagina', 'incorporado')),
    origem   text     NOT NULL,
    visitas  integer  NOT NULL DEFAULT 0,
    PRIMARY KEY (dia, tipo, origem)
);

CREATE TABLE leitura.acessos_arquivo_dia (
    dia          date     NOT NULL,
    tipo         text     NOT NULL CHECK (tipo IN ('imagem', 'feed', 'sitemap', 'download')),
    detalhe      text     NOT NULL,
    requisicoes  integer  NOT NULL DEFAULT 0,
    PRIMARY KEY (dia, tipo, detalhe)
);
