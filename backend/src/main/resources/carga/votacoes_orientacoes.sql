-- votacoesOrientacoes/csv/votacoesOrientacoes-{ano}.csv — guidance from parties, blocs, federations and
-- leaderships (Governo, Maioria, Minoria, Oposição). Replaces the guidance of the voting events in the file.
-- Columns: idVotacao, uriVotacao, siglaOrgao, descricao, siglaBancada ("PL", "Fdr PT-PCdoB-PV",
--          "Bl MdbPsdRepPode", "Governo"...), uriBancada (parties only), orientacao (empty in ~6%)

INSERT INTO core.partido (id_camara, sigla, nome, carga_id)
SELECT DISTINCT ON (core.id_da_uri(s."uriBancada")) core.id_da_uri(s."uriBancada"), s."siglaBancada",
       s."siglaBancada", :carga
  FROM stg s WHERE s."uriBancada" LIKE '%/partidos/%' AND core.id_da_uri(s."uriBancada") IS NOT NULL
 ORDER BY core.id_da_uri(s."uriBancada")
ON CONFLICT (id_camara) DO NOTHING
-- @@
DELETE FROM core.orientacao o
 USING core.votacao vt
 WHERE o.votacao_id = vt.id AND vt.id_camara IN (SELECT DISTINCT s."idVotacao" FROM stg s)
-- @@ gravadas
INSERT INTO core.orientacao (votacao_id, sigla, tipo_lideranca, partido_id, opcao_voto_id)
SELECT DISTINCT ON (vt.id, s."siglaBancada")
       vt.id,
       s."siglaBancada",
       CASE WHEN s."uriBancada" LIKE '%/partidos/%' THEN 'P' ELSE 'B' END,
       p.id,
       ov.id
  FROM stg s
  JOIN core.votacao vt    ON vt.id_camara = s."idVotacao"
  JOIN core.opcao_voto ov ON ov.nome = s.orientacao
  LEFT JOIN core.partido p ON s."uriBancada" LIKE '%/partidos/%' AND p.id_camara = core.id_da_uri(s."uriBancada")
 WHERE s."siglaBancada" <> ''
 ORDER BY vt.id, s."siglaBancada"
