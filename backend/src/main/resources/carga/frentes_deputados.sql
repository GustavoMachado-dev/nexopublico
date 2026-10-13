-- frentesDeputados/csv/frentesDeputados.csv — membros das frentes (~104 mil linhas). Substitui os membros
-- das frentes presentes no arquivo.
-- Colunas: id (frente), uri, titulo, deputado_.id, deputado_.uri, ..., deputado_.codTitulo (14 = Coordenador,
--          1004 = Membro), deputado_.titulo ("Coordenador", "Membro" e, com erro de digitação, "Coordernador")

DELETE FROM core.membro_frente m
 USING core.frente f
 WHERE m.frente_id = f.id
   AND f.id_camara IN (SELECT DISTINCT s.id::integer FROM stg s WHERE s.id ~ '^[0-9]+$')
-- @@ gravadas
INSERT INTO core.membro_frente (frente_id, deputado_id, titulo)
SELECT DISTINCT ON (f.id, d.id)
       f.id,
       d.id,
       CASE WHEN s."deputado_.codTitulo" = '14' OR s."deputado_.titulo" ILIKE 'coord%' THEN 'Coordenador'
            ELSE COALESCE(NULLIF(s."deputado_.titulo", ''), 'Membro') END
  FROM stg s
  JOIN core.frente f   ON f.id_camara = s.id::integer
  JOIN core.deputado d ON d.id_camara = s."deputado_.id"::integer
 WHERE s.id ~ '^[0-9]+$' AND s."deputado_.id" ~ '^[0-9]+$'
 ORDER BY f.id, d.id, s."deputado_.codTitulo"
