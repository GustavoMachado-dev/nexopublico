-- Parliamentary allowance (CEAP) expense entries in the accrual year. Individual suppliers' CPF is masked
-- (decision D-4 of the circulation specification). Amounts in reais.
SELECT d.ano,
       d.mes,
       d.data_documento,
       dep.id_camara                          AS deputado_id,
       dep.nome_parlamentar                   AS deputado_nome,
       p.sigla                                AS partido,
       d.uf,
       t.nome                                 AS categoria,
       CASE WHEN length(f.cnpj_cpf) = 11
            THEN '***.' || substr(f.cnpj_cpf, 4, 3) || '.' || substr(f.cnpj_cpf, 7, 3) || '-**'
            ELSE f.cnpj_cpf END               AS fornecedor_documento,
       f.nome                                 AS fornecedor_nome,
       d.num_documento,
       d.parcela,
       round(d.valor_documento / 100.0, 2)    AS valor_documento_reais,
       round(d.valor_glosa / 100.0, 2)        AS valor_glosa_reais,
       round(d.valor_liquido / 100.0, 2)      AS valor_liquido_reais,
       d.url_documento
  FROM core.despesa d
  LEFT JOIN core.deputado dep    ON dep.id = d.deputado_id
  LEFT JOIN core.partido p       ON p.id = d.partido_id
  LEFT JOIN core.tipo_despesa t  ON t.id = d.tipo_despesa_id
  LEFT JOIN core.fornecedor f    ON f.id = d.fornecedor_id
 WHERE d.ano = {ano}
 ORDER BY d.mes, dep.id_camara, d.data_documento, d.num_documento, d.id
