-- proposicoes/csv/proposicoes-{ano}.csv — legislative proposals with activity in the year, including old ones
-- (~45 thousand in 2024). Upsert by id_camara. Carries the latest status, the source of the current situation and body.
-- Columns: id, uri, siglaTipo, numero, ano ("0" for documents without a year), codTipo, descricaoTipo, ementa (empty
--          in ~4%), ementaDetalhada, keywords, dataApresentacao, uriOrgaoNumerador, uriPropAnterior,
--          uriPropPrincipal, uriPropPosterior, urlInteiroTeor, urnFinal, ultimoStatus_dataHora,
--          ultimoStatus_sequencia, ultimoStatus_uriRelator, ultimoStatus_idOrgao, ultimoStatus_siglaOrgao,
--          ultimoStatus_uriOrgao, ultimoStatus_regime, ultimoStatus_descricaoTramitacao,
--          ultimoStatus_idTipoTramitacao, ultimoStatus_descricaoSituacao, ultimoStatus_idSituacao,
--          ultimoStatus_despacho, ultimoStatus_apreciacao, ultimoStatus_url

-- Kinds that can become law: the base of the enactment rate.
INSERT INTO core.tipo_proposicao (cod_camara, sigla, nome, pode_virar_norma)
SELECT DISTINCT ON (s."codTipo"::integer) s."codTipo"::integer, s."siglaTipo", s."descricaoTipo",
       s."siglaTipo" IN ('PL', 'PLP', 'PEC', 'MPV', 'PDL')
  FROM stg s WHERE s."codTipo" ~ '^[0-9]+$'
 ORDER BY s."codTipo"::integer
ON CONFLICT (cod_camara) DO UPDATE SET sigla = EXCLUDED.sigla, nome = EXCLUDED.nome,
                                       pode_virar_norma = EXCLUDED.pode_virar_norma
-- @@
INSERT INTO core.situacao_proposicao (cod_camara, nome)
SELECT DISTINCT ON (s."ultimoStatus_idSituacao"::integer) s."ultimoStatus_idSituacao"::integer,
       s."ultimoStatus_descricaoSituacao"
  FROM stg s WHERE s."ultimoStatus_idSituacao" ~ '^[0-9]+$' AND s."ultimoStatus_descricaoSituacao" <> ''
 ORDER BY s."ultimoStatus_idSituacao"::integer
ON CONFLICT (cod_camara) DO UPDATE SET nome = EXCLUDED.nome
-- @@
-- Proceeding kind: identified by name (the proceedings do not carry the code); the code is filled in here.
INSERT INTO core.tipo_tramitacao (cod_camara, nome)
SELECT DISTINCT ON (s."ultimoStatus_descricaoTramitacao") NULLIF(s."ultimoStatus_idTipoTramitacao", ''),
       s."ultimoStatus_descricaoTramitacao"
  FROM stg s WHERE s."ultimoStatus_descricaoTramitacao" <> ''
 ORDER BY s."ultimoStatus_descricaoTramitacao"
ON CONFLICT DO NOTHING
-- @@
UPDATE core.tipo_tramitacao t SET cod_camara = x.cod
  FROM (SELECT DISTINCT ON (s."ultimoStatus_descricaoTramitacao") s."ultimoStatus_descricaoTramitacao" AS nome,
               s."ultimoStatus_idTipoTramitacao" AS cod
          FROM stg s WHERE s."ultimoStatus_idTipoTramitacao" <> ''
         ORDER BY s."ultimoStatus_descricaoTramitacao") x
 WHERE t.nome = x.nome AND t.cod_camara IS NULL
   AND NOT EXISTS (SELECT 1 FROM core.tipo_tramitacao o WHERE o.cod_camara = x.cod)
-- @@ gravadas
INSERT INTO core.proposicao (id_camara, tipo_proposicao_id, numero, ano, ementa, keywords, data_apresentacao,
                             situacao_id, orgao_atual_id, ultima_tramitacao_em, url_inteiro_teor,
                             relator_atual_id, regime, despacho_atual, carga_id, atualizado_em)
SELECT DISTINCT ON (s.id::integer)
       s.id::integer,
       t.id,
       s.numero::integer,
       s.ano::smallint,
       COALESCE(s.ementa, ''),
       NULLIF(s.keywords, ''),
       s."dataApresentacao"::timestamp,
       sp.id,
       o.id,
       NULLIF(s."ultimoStatus_dataHora", '')::timestamp,
       NULLIF(s."urlInteiroTeor", ''),
       r.id,
       NULLIF(s."ultimoStatus_regime", ''),
       NULLIF(s."ultimoStatus_despacho", ''),
       :carga,
       now()
  FROM stg s
  JOIN core.tipo_proposicao t           ON t.cod_camara = s."codTipo"::integer
  LEFT JOIN core.situacao_proposicao sp ON sp.cod_camara = NULLIF(s."ultimoStatus_idSituacao", '')::integer
  LEFT JOIN core.orgao o                ON o.id_camara = NULLIF(s."ultimoStatus_idOrgao", '')::integer
  LEFT JOIN core.deputado r             ON r.id_camara = core.id_da_uri(s."ultimoStatus_uriRelator")
 WHERE s.id ~ '^[0-9]+$' AND s.numero ~ '^[0-9]+$' AND s."dataApresentacao" <> ''
 ORDER BY s.id::integer, NULLIF(s."ultimoStatus_dataHora", '')::timestamp DESC NULLS LAST
ON CONFLICT (id_camara) DO UPDATE SET
       tipo_proposicao_id = EXCLUDED.tipo_proposicao_id, numero = EXCLUDED.numero, ano = EXCLUDED.ano,
       ementa = EXCLUDED.ementa, keywords = EXCLUDED.keywords, data_apresentacao = EXCLUDED.data_apresentacao,
       situacao_id = EXCLUDED.situacao_id, orgao_atual_id = EXCLUDED.orgao_atual_id,
       ultima_tramitacao_em = EXCLUDED.ultima_tramitacao_em, url_inteiro_teor = EXCLUDED.url_inteiro_teor,
       relator_atual_id = EXCLUDED.relator_atual_id, regime = EXCLUDED.regime,
       despacho_atual = EXCLUDED.despacho_atual, carga_id = EXCLUDED.carga_id, atualizado_em = now()
 WHERE core.proposicao.ultima_tramitacao_em IS NULL
    OR EXCLUDED.ultima_tramitacao_em >= core.proposicao.ultima_tramitacao_em
-- @@
-- Main proposal (when attached to another): only after all of them exist.
UPDATE core.proposicao p SET proposicao_principal_id = pp.id
  FROM stg s
  JOIN core.proposicao pp ON pp.id_camara = core.id_da_uri(s."uriPropPrincipal")
 WHERE s.id ~ '^[0-9]+$' AND p.id_camara = s.id::integer
   AND p.proposicao_principal_id IS DISTINCT FROM pp.id
