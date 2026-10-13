-- eventosOrgaos/csv/eventosOrgaos-{ano}.csv — órgãos responsáveis por cada evento. Substitui os vínculos
-- dos eventos presentes no arquivo.
-- Colunas: idEvento, uriEvento, idOrgao, uriOrgao, siglaOrgao

DELETE FROM core.evento_orgao eo
 USING core.evento e
 WHERE eo.evento_id = e.id
   AND e.id_camara IN (SELECT DISTINCT s."idEvento"::integer FROM stg s WHERE s."idEvento" ~ '^[0-9]+$')
-- @@ gravadas
INSERT INTO core.evento_orgao (evento_id, orgao_id)
SELECT DISTINCT e.id, o.id
  FROM stg s
  JOIN core.evento e ON e.id_camara = s."idEvento"::integer
  JOIN core.orgao o  ON o.id_camara = s."idOrgao"::integer
 WHERE s."idEvento" ~ '^[0-9]+$' AND s."idOrgao" ~ '^[0-9]+$'
