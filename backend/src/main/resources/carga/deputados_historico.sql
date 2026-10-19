-- deputadosHistorico/csv/deputadosHistorico.csv — cada mudança de partido, situação ou UF de cada
-- deputado (~53 mil linhas). O arquivo é completo: substitui todos os mandatos.
-- Colunas: id, uri, dataInicio, dataFim ("2011-02-01 00:00:00.0"), idLegislatura, nome, siglaPartido,
--          siglaUf, idPartido, condicao, situacao, descricao
-- Situação e partido vêm vazios em parte das linhas (sobretudo legislaturas antigas).
-- dataFim nunca vem vazia: no registro mais recente de cada deputado (o vigente), a Câmara grava ali o
-- instante em que o arquivo foi gerado, não uma data de encerramento real (duas pessoas sem nenhuma
-- relação podem ter exatamente o mesmo dataFim no último registro). Por isso o vigente é identificado
-- pelo maior dataInicio do deputado, não pelo valor de dataFim: só ele recebe fim = null.

-- Partidos citados que ainda não existem (ex.: extintos): entram com o mínimo.
INSERT INTO core.partido (id_camara, sigla, nome, carga_id)
SELECT DISTINCT ON (s."idPartido"::integer) s."idPartido"::integer, s."siglaPartido", s."siglaPartido", :carga
  FROM stg s
 WHERE s."idPartido" ~ '^[0-9]+$' AND s."siglaPartido" <> ''
 ORDER BY s."idPartido"::integer
ON CONFLICT (id_camara) DO NOTHING
-- @@
DELETE FROM core.deputado_mandato
-- @@ gravadas
INSERT INTO core.deputado_mandato (deputado_id, legislatura_id, partido_id, uf, nome_eleitoral, situacao,
                                   condicao_eleitoral, inicio, fim)
SELECT d.id,
       l.id,
       p.id,
       u.sigla,
       NULLIF(s.nome, ''),
       NULLIF(s.situacao, ''),
       NULLIF(s.condicao, ''),
       s."dataInicio"::timestamp::date,
       CASE WHEN row_number() OVER (PARTITION BY s.id ORDER BY s."dataInicio"::timestamp DESC) = 1 THEN NULL
            ELSE GREATEST(NULLIF(s."dataFim", '')::timestamp::date, s."dataInicio"::timestamp::date)
       END
  FROM stg s
  JOIN core.deputado d    ON d.id_camara = s.id::integer
  JOIN core.legislatura l ON l.id = s."idLegislatura"::smallint
  LEFT JOIN core.partido p ON p.id_camara = NULLIF(s."idPartido", '')::integer
  LEFT JOIN core.uf u      ON u.sigla = s."siglaUf"
 WHERE s.id ~ '^[0-9]+$' AND s."dataInicio" <> ''
