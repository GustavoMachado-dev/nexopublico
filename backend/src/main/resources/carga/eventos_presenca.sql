-- eventosPresencaDeputados/csv/eventosPresencaDeputados-{ano}.csv — presença registrada em eventos já
-- ocorridos. Substitui as presenças dos eventos presentes no arquivo.
-- Colunas: idEvento, uriEvento, dataHoraInicio, idDeputado, uriDeputado

DELETE FROM core.presenca_evento pe
 USING core.evento e
 WHERE pe.evento_id = e.id
   AND e.id_camara IN (SELECT DISTINCT s."idEvento"::integer FROM stg s WHERE s."idEvento" ~ '^[0-9]+$')
-- @@ gravadas
INSERT INTO core.presenca_evento (evento_id, deputado_id)
SELECT DISTINCT e.id, d.id
  FROM stg s
  JOIN core.evento e   ON e.id_camara = s."idEvento"::integer
  JOIN core.deputado d ON d.id_camara = s."idDeputado"::integer
 WHERE s."idEvento" ~ '^[0-9]+$' AND s."idDeputado" ~ '^[0-9]+$'
