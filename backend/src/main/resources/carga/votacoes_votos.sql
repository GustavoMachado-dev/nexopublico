-- votacoesVotos/csv/votacoesVotos-{ano}.csv — individual votes of the roll-call voting events (~116 thousand in 2024).
-- Replaces the votes of the voting events in the file and flags them as roll-call.
-- Columns: idVotacao, uriVotacao, dataHoraVoto, voto ("Sim", "Não", "Abstenção", "Obstrução", "Artigo 17"),
--          deputado_id, deputado_uri, deputado_nome, deputado_siglaPartido, deputado_uriPartido,
--          deputado_siglaUf, deputado_idLegislatura, deputado_urlFoto
-- The vote's party is the deputy's party ON THE DATE of the voting event (it comes from the file itself).

INSERT INTO core.partido (id_camara, sigla, nome, carga_id)
SELECT DISTINCT ON (core.id_da_uri(s."deputado_uriPartido")) core.id_da_uri(s."deputado_uriPartido"),
       s."deputado_siglaPartido", s."deputado_siglaPartido", :carga
  FROM stg s WHERE core.id_da_uri(s."deputado_uriPartido") IS NOT NULL AND s."deputado_siglaPartido" <> ''
 ORDER BY core.id_da_uri(s."deputado_uriPartido")
ON CONFLICT (id_camara) DO NOTHING
-- @@
DELETE FROM core.voto v
 USING core.votacao vt
 WHERE v.votacao_id = vt.id AND v.legislatura_id = vt.legislatura_id
   AND vt.id_camara IN (SELECT DISTINCT s."idVotacao" FROM stg s)
-- @@ gravadas
INSERT INTO core.voto (legislatura_id, votacao_id, deputado_id, partido_id, opcao_voto_id)
SELECT DISTINCT ON (vt.id, d.id) vt.legislatura_id, vt.id, d.id, p.id, ov.id
  FROM stg s
  JOIN core.votacao vt    ON vt.id_camara = s."idVotacao"
  JOIN core.deputado d    ON d.id_camara = s.deputado_id::integer
  JOIN core.opcao_voto ov ON ov.nome = s.voto
  LEFT JOIN core.partido p ON p.id_camara = core.id_da_uri(s."deputado_uriPartido")
 WHERE s.deputado_id ~ '^[0-9]+$'
 ORDER BY vt.id, d.id, s."dataHoraVoto" DESC
-- @@
UPDATE core.votacao SET nominal = true
 WHERE NOT nominal AND id_camara IN (SELECT DISTINCT s."idVotacao" FROM stg s)
