-- Roll-call votes of the year, one per deputy and voting event, with the Government's guidance (when there was one).
SELECT v.id_camara                            AS votacao_id,
       v.data,
       d.id_camara                            AS deputado_id,
       d.nome_parlamentar                     AS deputado_nome,
       p.sigla                                AS partido,
       ov.nome                                AS voto,
       (SELECT og.nome FROM core.orientacao o JOIN core.opcao_voto og ON og.id = o.opcao_voto_id
         WHERE o.votacao_id = v.id AND o.sigla = 'Governo' LIMIT 1) AS orientacao_governo
  FROM core.voto vo
  JOIN core.votacao v         ON v.id = vo.votacao_id AND v.legislatura_id = vo.legislatura_id
  JOIN core.deputado d        ON d.id = vo.deputado_id
  LEFT JOIN core.partido p    ON p.id = vo.partido_id
  LEFT JOIN core.opcao_voto ov ON ov.id = vo.opcao_voto_id
 WHERE v.data >= make_date({ano}, 1, 1) AND v.data < make_date({ano} + 1, 1, 1)
 ORDER BY v.data, v.id_camara, d.id_camara
