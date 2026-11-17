-- orgaos/csv/orgaos.csv — every legislative body (~3,900). Upsert by id_camara.
-- Columns: uri, sigla, apelido, nome, nomePublicacao, codTipoOrgao, tipoOrgao, dataInicio, dataInstalacao,
--          dataFim, dataFimOriginal, codSituacao, descricaoSituacao, casa, sala, urlWebsite

INSERT INTO core.tipo_orgao (cod_camara, nome)
SELECT DISTINCT ON (s."codTipoOrgao"::integer) s."codTipoOrgao"::integer, s."tipoOrgao"
  FROM stg s WHERE s."codTipoOrgao" ~ '^[0-9]+$'
 ORDER BY s."codTipoOrgao"::integer
ON CONFLICT (cod_camara) DO UPDATE SET nome = EXCLUDED.nome
-- @@ gravadas
INSERT INTO core.orgao (id_camara, sigla, nome, apelido, tipo_orgao_id, nome_publicacao, data_inicio, data_fim,
                        situacao, casa, sala, carga_id, atualizado_em)
SELECT DISTINCT ON (core.id_da_uri(s.uri))
       core.id_da_uri(s.uri),
       COALESCE(NULLIF(s.sigla, ''), NULLIF(s.apelido, ''), s.nome),
       s.nome,
       NULLIF(s.apelido, ''),
       t.id,
       NULLIF(s."nomePublicacao", ''),
       NULLIF(s."dataInicio", '')::timestamp::date,
       NULLIF(s."dataFim", '')::timestamp::date,
       NULLIF(s."descricaoSituacao", ''),
       NULLIF(s.casa, ''),
       NULLIF(s.sala, ''),
       :carga,
       now()
  FROM stg s
  LEFT JOIN core.tipo_orgao t ON t.cod_camara = NULLIF(s."codTipoOrgao", '')::integer
 WHERE core.id_da_uri(s.uri) IS NOT NULL
 ORDER BY core.id_da_uri(s.uri)
ON CONFLICT (id_camara) DO UPDATE SET
       sigla = EXCLUDED.sigla, nome = EXCLUDED.nome, apelido = EXCLUDED.apelido,
       tipo_orgao_id = EXCLUDED.tipo_orgao_id, nome_publicacao = EXCLUDED.nome_publicacao,
       data_inicio = EXCLUDED.data_inicio, data_fim = EXCLUDED.data_fim, situacao = EXCLUDED.situacao,
       casa = EXCLUDED.casa, sala = EXCLUDED.sala, carga_id = EXCLUDED.carga_id, atualizado_em = now()
