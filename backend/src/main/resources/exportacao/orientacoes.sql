-- Caucus guidance as the Chamber publishes it: parties, blocs and leaderships (Governo, Maioria, Minoria...).
SELECT v.id_camara                            AS votacao_id,
       v.data,
       o.sigla                                AS bancada,
       o.tipo_lideranca,
       p.sigla                                AS partido,
       ov.nome                                AS orientacao
  FROM core.orientacao o
  JOIN core.votacao v          ON v.id = o.votacao_id
  LEFT JOIN core.partido p     ON p.id = o.partido_id
  LEFT JOIN core.opcao_voto ov ON ov.id = o.opcao_voto_id
 WHERE v.data >= make_date({ano}, 1, 1) AND v.data < make_date({ano} + 1, 1, 1)
 ORDER BY v.data, v.id_camara, o.sigla
