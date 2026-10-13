-- frentes/csv/frentes.csv — frentes parlamentares desde a 52ª legislatura (~1.400). Upsert por id_camara.
-- Colunas: id, uri, titulo, dataCriacao, idLegislatura, telefone, email, keywords, idSituacao, situacao
--          (texto livre com quebras de linha), urlWebsite, urlDocumento, coordenador_id ("0" = sem), ...

-- @@ gravadas
INSERT INTO core.frente (id_camara, titulo, legislatura_id, coordenador_id, situacao, url_documento,
                         data_criacao, telefone, carga_id, atualizado_em)
SELECT DISTINCT ON (s.id::integer)
       s.id::integer,
       s.titulo,
       l.id,
       d.id,
       NULLIF(regexp_replace(s.situacao, '\s+', ' ', 'g'), ''),
       NULLIF(s."urlDocumento", ''),
       NULLIF(s."dataCriacao", '')::date,
       NULLIF(s.telefone, ''),
       :carga,
       now()
  FROM stg s
  JOIN core.legislatura l   ON l.id = s."idLegislatura"::smallint
  LEFT JOIN core.deputado d ON d.id_camara = NULLIF(NULLIF(s.coordenador_id, ''), '0')::integer
 WHERE s.id ~ '^[0-9]+$'
 ORDER BY s.id::integer
ON CONFLICT (id_camara) DO UPDATE SET
       titulo = EXCLUDED.titulo, legislatura_id = EXCLUDED.legislatura_id,
       coordenador_id = EXCLUDED.coordenador_id, situacao = EXCLUDED.situacao,
       url_documento = EXCLUDED.url_documento, data_criacao = EXCLUDED.data_criacao,
       telefone = EXCLUDED.telefone, carga_id = EXCLUDED.carga_id, atualizado_em = now()
