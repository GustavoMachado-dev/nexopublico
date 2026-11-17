-- proposicoesTemas/csv/proposicoesTemas-{ano}.csv — themes of the proposals. There is no id column: it comes
-- from uriProposicao. Replaces the themes of the proposals in the file.
-- Columns: uriProposicao, siglaTipo, numero, ano, codTema, tema, relevancia

INSERT INTO core.tema (cod_camara, nome)
SELECT DISTINCT ON (s."codTema"::integer) s."codTema"::integer, s.tema
  FROM stg s WHERE s."codTema" ~ '^[0-9]+$'
 ORDER BY s."codTema"::integer
ON CONFLICT (cod_camara) DO UPDATE SET nome = EXCLUDED.nome
-- @@
DELETE FROM core.proposicao_tema pt
 USING core.proposicao p
 WHERE pt.proposicao_id = p.id
   AND p.id_camara IN (SELECT DISTINCT core.id_da_uri(s."uriProposicao") FROM stg s)
-- @@ gravadas
INSERT INTO core.proposicao_tema (proposicao_id, tema_id, relevancia)
SELECT DISTINCT ON (p.id, t.id) p.id, t.id, NULLIF(s.relevancia, '')::smallint
  FROM stg s
  JOIN core.proposicao p ON p.id_camara = core.id_da_uri(s."uriProposicao")
  JOIN core.tema t       ON t.cod_camara = s."codTema"::integer
 WHERE s."codTema" ~ '^[0-9]+$'
 ORDER BY p.id, t.id
