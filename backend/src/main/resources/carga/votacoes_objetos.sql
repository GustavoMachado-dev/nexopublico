-- votacoesObjetos/csv/votacoesObjetos-{ano}.csv — proposições que foram objeto (candidatas) de cada votação.
-- Grava como papel 2 e define a proposição objeto principal da votação (a primeira do arquivo).
-- Colunas: idVotacao, uriVotacao, data, descricao, proposicao_id, proposicao_uri, proposicao_ementa,
--          proposicao_codTipo, proposicao_siglaTipo, proposicao_numero, proposicao_ano, proposicao_titulo
-- Proposições ainda não carregadas são ignoradas (a busca sob demanda as traz quando alguém as abrir).

DELETE FROM core.votacao_proposicao vp
 USING core.votacao vt
 WHERE vp.votacao_id = vt.id AND vp.papel = 2
   AND vt.id_camara IN (SELECT DISTINCT s."idVotacao" FROM stg s)
-- @@ gravadas
INSERT INTO core.votacao_proposicao (votacao_id, proposicao_id, papel)
SELECT DISTINCT vt.id, p.id, 2
  FROM stg s
  JOIN core.votacao vt   ON vt.id_camara = s."idVotacao"
  JOIN core.proposicao p ON p.id_camara = s.proposicao_id::integer
 WHERE s.proposicao_id ~ '^[0-9]+$'
-- @@
UPDATE core.votacao vt SET proposicao_objeto_id = x.proposicao_id
  FROM (SELECT DISTINCT ON (s."idVotacao") s."idVotacao" AS id_votacao, p.id AS proposicao_id
          FROM stg s JOIN core.proposicao p ON p.id_camara = s.proposicao_id::integer
         WHERE s.proposicao_id ~ '^[0-9]+$'
         ORDER BY s."idVotacao") x
 WHERE vt.id_camara = x.id_votacao AND vt.proposicao_objeto_id IS DISTINCT FROM x.proposicao_id
