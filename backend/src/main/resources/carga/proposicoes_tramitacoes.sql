-- proposicoesTramitacoes/csv/proposicoesTramitacoes-{ano}.csv — tramitações ocorridas no ano (~103 mil em
-- 2024). Upsert por (proposição, sequência). Só entram tramitações de proposições já carregadas.
-- Colunas: idTramitacao, dataHora, sequencia, uriProposicao, siglaTipo (sempre vazio), numero, ano,
--          siglaOrgao, uriOrgao, regime, descricaoTramitacao (sem código), codSituacao (sem descrição),
--          despacho, url
-- O arquivo repete ~0,1% das sequências: fica a mais recente.

INSERT INTO core.tipo_tramitacao (nome)
SELECT DISTINCT s."descricaoTramitacao" FROM stg s WHERE s."descricaoTramitacao" <> ''
ON CONFLICT DO NOTHING
-- @@
-- Situações sem descrição ainda: o nome definitivo vem do último status, na carga de proposições.
INSERT INTO core.situacao_proposicao (cod_camara, nome)
SELECT DISTINCT s."codSituacao"::integer, 'Situação ' || s."codSituacao"
  FROM stg s WHERE s."codSituacao" ~ '^[0-9]+$'
ON CONFLICT (cod_camara) DO NOTHING
-- @@ gravadas
INSERT INTO core.tramitacao (proposicao_id, sequencia, data_hora, orgao_id, tipo_tramitacao_id, situacao_id,
                             regime, despacho)
SELECT DISTINCT ON (p.id, s.sequencia::integer)
       p.id,
       s.sequencia::integer,
       s."dataHora"::timestamp,
       o.id,
       tt.id,
       sp.id,
       NULLIF(s.regime, ''),
       NULLIF(s.despacho, '')
  FROM stg s
  JOIN core.proposicao p                ON p.id_camara = core.id_da_uri(s."uriProposicao")
  LEFT JOIN core.orgao o                ON o.id_camara = core.id_da_uri(s."uriOrgao")
  LEFT JOIN core.tipo_tramitacao tt     ON tt.nome = s."descricaoTramitacao"
  LEFT JOIN core.situacao_proposicao sp ON sp.cod_camara = NULLIF(s."codSituacao", '')::integer
 WHERE s.sequencia ~ '^[0-9]+$' AND s."dataHora" <> ''
 ORDER BY p.id, s.sequencia::integer, s."dataHora"::timestamp DESC
ON CONFLICT (proposicao_id, sequencia) DO UPDATE SET
       data_hora = EXCLUDED.data_hora, orgao_id = EXCLUDED.orgao_id,
       tipo_tramitacao_id = EXCLUDED.tipo_tramitacao_id, situacao_id = EXCLUDED.situacao_id,
       regime = EXCLUDED.regime, despacho = EXCLUDED.despacho
