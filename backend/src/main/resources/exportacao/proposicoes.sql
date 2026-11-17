-- Legislative proposals of the year (the proposal's year, the one in its number), with themes and authoring deputies.
SELECT p.id_camara                            AS proposicao_id,
       tp.sigla                               AS tipo,
       p.numero,
       p.ano,
       p.data_apresentacao,
       p.ementa,
       s.nome                                 AS situacao,
       o.sigla                                AS orgao_atual,
       (SELECT string_agg(t.nome, '|' ORDER BY t.nome)
          FROM core.proposicao_tema pt JOIN core.tema t ON t.id = pt.tema_id
         WHERE pt.proposicao_id = p.id)       AS temas,
       (SELECT string_agg(d.id_camara::text, '|' ORDER BY a.ordem)
          FROM core.autoria a JOIN core.deputado d ON d.id = a.deputado_id
         WHERE a.proposicao_id = p.id)        AS autores_deputados,
       p.url_inteiro_teor
  FROM core.proposicao p
  LEFT JOIN core.tipo_proposicao tp      ON tp.id = p.tipo_proposicao_id
  LEFT JOIN core.situacao_proposicao s   ON s.id = p.situacao_id
  LEFT JOIN core.orgao o                 ON o.id = p.orgao_atual_id
 WHERE p.ano = {ano}
 ORDER BY p.id_camara
