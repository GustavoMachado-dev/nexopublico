-- votacoesProposicoes/csv/votacoesProposicoes-{ano}.csv — proposals affected by each voting event (role 1).
-- Columns: idVotacao, uriVotacao, data, descricao, proposicao_id, proposicao_uri, proposicao_titulo,
--          proposicao_ementa, proposicao_codTipo, proposicao_siglaTipo, proposicao_numero, proposicao_ano

DELETE FROM core.votacao_proposicao vp
 USING core.votacao vt
 WHERE vp.votacao_id = vt.id AND vp.papel = 1
   AND vt.id_camara IN (SELECT DISTINCT s."idVotacao" FROM stg s)
-- @@ gravadas
INSERT INTO core.votacao_proposicao (votacao_id, proposicao_id, papel)
SELECT DISTINCT vt.id, p.id, 1
  FROM stg s
  JOIN core.votacao vt   ON vt.id_camara = s."idVotacao"
  JOIN core.proposicao p ON p.id_camara = s.proposicao_id::integer
 WHERE s.proposicao_id ~ '^[0-9]+$'
-- @@
-- Voting event without a defined object: uses the affected proposal.
UPDATE core.votacao vt SET proposicao_objeto_id = x.proposicao_id
  FROM (SELECT DISTINCT ON (s."idVotacao") s."idVotacao" AS id_votacao, p.id AS proposicao_id
          FROM stg s JOIN core.proposicao p ON p.id_camara = s.proposicao_id::integer
         WHERE s.proposicao_id ~ '^[0-9]+$'
         ORDER BY s."idVotacao") x
 WHERE vt.id_camara = x.id_votacao AND vt.proposicao_objeto_id IS NULL
