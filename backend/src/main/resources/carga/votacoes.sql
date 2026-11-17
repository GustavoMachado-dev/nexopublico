-- votacoes/csv/votacoes-{ano}.csv — every voting event of the year, roll-call and symbolic (~10 thousand in 2024).
-- Upsert by id_camara. The "nominal" flag and the voted proposal come from the votes and objects loads.
-- Columns: id ("2355879-47"), uri, data, dataHoraRegistro, idOrgao, uriOrgao, siglaOrgao, idEvento ("0" = none),
--          uriEvento, aprovacao ("1"/"0"/empty), votosSim, votosNao, votosOutros, descricao, ...

-- @@ gravadas
INSERT INTO core.votacao (id_camara, legislatura_id, data, data_hora_registro, orgao_id, evento_id, descricao,
                          aprovacao, votos_sim, votos_nao, votos_outros, carga_id)
SELECT DISTINCT ON (s.id)
       s.id,
       l.id,
       s.data::date,
       NULLIF(s."dataHoraRegistro", '')::timestamp,
       o.id,
       e.id,
       NULLIF(s.descricao, ''),
       CASE s.aprovacao WHEN '1' THEN true WHEN '0' THEN false END,
       NULLIF(s."votosSim", '')::smallint,
       NULLIF(s."votosNao", '')::smallint,
       NULLIF(s."votosOutros", '')::smallint,
       :carga
  FROM stg s
  JOIN core.legislatura l ON s.data::date BETWEEN l.data_inicio AND l.data_fim
  JOIN core.orgao o       ON o.id_camara = s."idOrgao"::integer
  LEFT JOIN core.evento e ON e.id_camara = NULLIF(NULLIF(s."idEvento", ''), '0')::integer
 WHERE s.id <> '' AND s.data <> '' AND s."idOrgao" ~ '^[0-9]+$'
 ORDER BY s.id, l.id DESC
ON CONFLICT (id_camara) DO UPDATE SET
       legislatura_id = EXCLUDED.legislatura_id, data = EXCLUDED.data,
       data_hora_registro = EXCLUDED.data_hora_registro, orgao_id = EXCLUDED.orgao_id,
       evento_id = EXCLUDED.evento_id, descricao = EXCLUDED.descricao, aprovacao = EXCLUDED.aprovacao,
       votos_sim = EXCLUDED.votos_sim, votos_nao = EXCLUDED.votos_nao, votos_outros = EXCLUDED.votos_outros,
       carga_id = EXCLUDED.carga_id
