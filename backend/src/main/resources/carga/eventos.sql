-- eventos/csv/eventos-{ano}.csv — reuniões, sessões e audiências (~2.400 em 2024). Upsert por id_camara.
-- Colunas: id, uri, urlDocumentoPauta, dataHoraInicio, dataHoraFim, situacao, descricao, descricaoTipo,
--          localExterno, localCamara.nome, localCamara.predio, localCamara.sala, localCamara.andar
-- Tipo e situação vêm só como texto: os ids são nossos.

INSERT INTO core.tipo_evento (nome)
SELECT DISTINCT s."descricaoTipo" FROM stg s WHERE s."descricaoTipo" <> ''
ON CONFLICT (nome) DO NOTHING
-- @@
INSERT INTO core.situacao_evento (nome)
SELECT DISTINCT s.situacao FROM stg s WHERE s.situacao <> ''
ON CONFLICT (nome) DO NOTHING
-- @@ gravadas
INSERT INTO core.evento (id_camara, data_hora_inicio, data_hora_fim, tipo_evento_id, situacao_evento_id,
                         descricao, local, url_registro, url_documento_pauta, carga_id, atualizado_em)
SELECT DISTINCT ON (s.id::integer)
       s.id::integer,
       s."dataHoraInicio"::timestamp,
       NULLIF(s."dataHoraFim", '')::timestamp,
       te.id,
       se.id,
       NULLIF(s.descricao, ''),
       COALESCE(NULLIF(s."localCamara.nome", ''), NULLIF(s."localExterno", '')),
       NULL,
       NULLIF(s."urlDocumentoPauta", ''),
       :carga,
       now()
  FROM stg s
  LEFT JOIN core.tipo_evento te     ON te.nome = s."descricaoTipo"
  LEFT JOIN core.situacao_evento se ON se.nome = s.situacao
 WHERE s.id ~ '^[0-9]+$' AND s."dataHoraInicio" <> ''
 ORDER BY s.id::integer
ON CONFLICT (id_camara) DO UPDATE SET
       data_hora_inicio = EXCLUDED.data_hora_inicio, data_hora_fim = EXCLUDED.data_hora_fim,
       tipo_evento_id = EXCLUDED.tipo_evento_id, situacao_evento_id = EXCLUDED.situacao_evento_id,
       descricao = EXCLUDED.descricao, local = EXCLUDED.local,
       url_documento_pauta = EXCLUDED.url_documento_pauta, carga_id = EXCLUDED.carga_id, atualizado_em = now()
