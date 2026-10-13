-- deputadosHistorico/csv/deputadosHistorico.csv — cada mudança de partido, situação ou UF de cada
-- deputado (~53 mil linhas). O arquivo é completo: substitui todos os mandatos.
-- Colunas: id, uri, dataInicio, dataFim ("2011-02-01 00:00:00.0"), idLegislatura, nome, siglaPartido,
--          siglaUf, idPartido, condicao, situacao, descricao
-- Situação e partido vêm vazios em parte das linhas (sobretudo legislaturas antigas).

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
       GREATEST(NULLIF(s."dataFim", '')::timestamp::date, s."dataInicio"::timestamp::date)
  FROM stg s
  JOIN core.deputado d    ON d.id_camara = s.id::integer
  JOIN core.legislatura l ON l.id = s."idLegislatura"::smallint
  LEFT JOIN core.partido p ON p.id_camara = NULLIF(s."idPartido", '')::integer
  LEFT JOIN core.uf u      ON u.sigla = s."siglaUf"
 WHERE s.id ~ '^[0-9]+$' AND s."dataInicio" <> ''
