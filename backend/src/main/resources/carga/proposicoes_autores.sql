-- proposicoesAutores/csv/proposicoesAutores-{ano}.csv — authors of the proposals (~97 thousand in 2024).
-- Replaces the authors of the proposals in the file.
-- Columns: idProposicao, uriProposicao, idDeputadoAutor (empty when the author is not a deputy), uriAutor (deputy
--          or body), codTipoAutor, tipoAutor, nomeAutor, siglaPartidoAutor, uriPartidoAutor, siglaUFAutor,
--          ordemAssinatura, proponente ("1"/"0")

INSERT INTO core.tipo_autor (cod_camara, nome)
SELECT DISTINCT ON (s."codTipoAutor"::integer) s."codTipoAutor"::integer, s."tipoAutor"
  FROM stg s WHERE s."codTipoAutor" ~ '^[0-9]+$'
 ORDER BY s."codTipoAutor"::integer
ON CONFLICT (cod_camara) DO UPDATE SET nome = EXCLUDED.nome
-- @@
DELETE FROM core.autoria a
 USING core.proposicao p
 WHERE a.proposicao_id = p.id
   AND p.id_camara IN (SELECT DISTINCT s."idProposicao"::integer FROM stg s WHERE s."idProposicao" ~ '^[0-9]+$')
-- @@ gravadas
INSERT INTO core.autoria (proposicao_id, ordem, deputado_id, orgao_id, nome, tipo_autor_id, proponente)
SELECT DISTINCT ON (p.id, s."ordemAssinatura"::smallint)
       p.id,
       s."ordemAssinatura"::smallint,
       d.id,
       o.id,
       s."nomeAutor",
       ta.id,
       s.proponente = '1'
  FROM stg s
  JOIN core.proposicao p      ON p.id_camara = s."idProposicao"::integer
  LEFT JOIN core.deputado d   ON d.id_camara = NULLIF(s."idDeputadoAutor", '')::integer
  LEFT JOIN core.orgao o      ON s."uriAutor" LIKE '%/orgaos/%' AND o.id_camara = core.id_da_uri(s."uriAutor")
  LEFT JOIN core.tipo_autor ta ON ta.cod_camara = NULLIF(s."codTipoAutor", '')::integer
 WHERE s."idProposicao" ~ '^[0-9]+$' AND s."ordemAssinatura" ~ '^[0-9]+$'
 ORDER BY p.id, s."ordemAssinatura"::smallint
