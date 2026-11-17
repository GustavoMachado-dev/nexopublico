-- Voting events of the year (voting date), with the tally recorded by the Chamber.
SELECT v.id_camara                            AS votacao_id,
       v.data,
       v.data_hora_registro,
       o.sigla                                AS orgao,
       v.descricao,
       pr.id_camara                           AS proposicao_id,
       tp.sigla || ' ' || pr.numero || '/' || pr.ano AS proposicao,
       v.aprovacao                            AS aprovada,
       v.nominal,
       v.votos_sim,
       v.votos_nao,
       v.votos_outros
  FROM core.votacao v
  LEFT JOIN core.orgao o            ON o.id = v.orgao_id
  LEFT JOIN core.proposicao pr      ON pr.id = v.proposicao_objeto_id
  LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
 WHERE v.data >= make_date({ano}, 1, 1) AND v.data < make_date({ano} + 1, 1, 1)
 ORDER BY v.data, v.id_camara
