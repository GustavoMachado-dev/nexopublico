-- deputadosHistorico/csv/deputadosHistorico.csv — every change of party, status or state of each
-- deputy (~53 thousand rows). The file is complete: it replaces all mandates.
-- Colunas: id, uri, dataInicio, dataFim ("2011-02-01 00:00:00.0"), idLegislatura, nome, siglaPartido,
--          siglaUf, idPartido, condicao, situacao, descricao
-- Status and party are empty in some rows (mostly old legislative terms).
-- dataFim is never empty: in each deputy's most recent record (the current one), the Chamber writes there the
-- moment the file was generated, not a real end date (two unrelated people can have exactly the same
-- dataFim in their last record). That is why the current record is identified by the deputy's latest
-- dataInicio, not by the dataFim value: only that record gets fim = null.

-- Parties mentioned that do not exist yet (e.g. dissolved ones): inserted with the minimum.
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
