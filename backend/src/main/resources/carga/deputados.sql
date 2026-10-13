-- deputados/csv/deputados.csv — todos os deputados desde 1826 (~7.900). Upsert por id_camara.
-- Colunas: uri, nome, idLegislaturaInicial, idLegislaturaFinal, nomeCivil, cpf (sempre vazio), siglaSexo,
--          urlRedeSocial (lista separada por vírgula), urlWebsite, dataNascimento, dataFalecimento,
--          ufNascimento, municipioNascimento

-- @@ gravadas
INSERT INTO core.deputado (id_camara, nome_parlamentar, nome_civil, sexo, data_nascimento, data_falecimento,
                           uf_nascimento, municipio_nascimento, url_website, redes_sociais,
                           legislatura_inicial, legislatura_final, carga_id, atualizado_em)
SELECT DISTINCT ON (core.id_da_uri(s.uri))
       core.id_da_uri(s.uri),
       s.nome,
       NULLIF(s."nomeCivil", ''),
       CASE WHEN s."siglaSexo" IN ('M', 'F') THEN s."siglaSexo" END,
       NULLIF(s."dataNascimento", '')::date,
       NULLIF(s."dataFalecimento", '')::date,
       u.sigla,
       NULLIF(s."municipioNascimento", ''),
       NULLIF(s."urlWebsite", ''),
       CASE WHEN NULLIF(s."urlRedeSocial", '') IS NOT NULL
            THEN string_to_array(regexp_replace(trim(s."urlRedeSocial"), '\s*,\s*', ',', 'g'), ',') END,
       NULLIF(s."idLegislaturaInicial", '')::smallint,
       NULLIF(s."idLegislaturaFinal", '')::smallint,
       :carga,
       now()
  FROM stg s
  LEFT JOIN core.uf u ON u.sigla = s."ufNascimento"
 WHERE core.id_da_uri(s.uri) IS NOT NULL
 ORDER BY core.id_da_uri(s.uri)
ON CONFLICT (id_camara) DO UPDATE SET
       nome_parlamentar     = EXCLUDED.nome_parlamentar,
       nome_civil           = EXCLUDED.nome_civil,
       sexo                 = EXCLUDED.sexo,
       data_nascimento      = EXCLUDED.data_nascimento,
       data_falecimento     = EXCLUDED.data_falecimento,
       uf_nascimento        = EXCLUDED.uf_nascimento,
       municipio_nascimento = EXCLUDED.municipio_nascimento,
       url_website          = EXCLUDED.url_website,
       redes_sociais        = EXCLUDED.redes_sociais,
       legislatura_inicial  = EXCLUDED.legislatura_inicial,
       legislatura_final    = EXCLUDED.legislatura_final,
       carga_id             = EXCLUDED.carga_id,
       atualizado_em        = now()
