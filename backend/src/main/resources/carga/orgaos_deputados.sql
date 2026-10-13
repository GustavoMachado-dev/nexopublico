-- orgaosDeputados/csv/orgaosDeputados-L{legislatura}.csv — composição dos órgãos na legislatura.
-- Parâmetro :legislatura. Substitui os vínculos iniciados dentro da legislatura.
-- Colunas: uriOrgao, siglaOrgao, nomeOrgao, nomePublicacaoOrgao, uriDeputado, nomeDeputado, siglaPartido,
--          siglaUF, cargo, dataInicio, dataFim
-- O arquivo repete algumas linhas (mesmo órgão, deputado, início e cargo): DISTINCT ON.

DELETE FROM core.membro_orgao m
 USING core.legislatura l
 WHERE l.id = CAST(:legislatura AS smallint)
   AND m.inicio BETWEEN l.data_inicio AND l.data_fim
-- @@ gravadas
INSERT INTO core.membro_orgao (orgao_id, deputado_id, titulo, inicio, fim)
SELECT DISTINCT ON (o.id, d.id, s."dataInicio"::date, s.cargo)
       o.id, d.id, s.cargo, s."dataInicio"::date, NULLIF(s."dataFim", '')::date
  FROM stg s
  JOIN core.orgao o    ON o.id_camara = core.id_da_uri(s."uriOrgao")
  JOIN core.deputado d ON d.id_camara = core.id_da_uri(s."uriDeputado")
 WHERE s."dataInicio" <> '' AND s.cargo <> ''
 ORDER BY o.id, d.id, s."dataInicio"::date, s.cargo, NULLIF(s."dataFim", '')::date DESC NULLS FIRST
ON CONFLICT (orgao_id, deputado_id, inicio, titulo) DO UPDATE SET fim = EXCLUDED.fim
