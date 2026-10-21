-- Métricas de cada deputado no ano (leitura.resumo_deputado), com numeradores e denominadores, para que as
-- porcentagens do site possam ser refeitas ou recalculadas com outro critério. {ano} é um inteiro validado.
SELECT r.ano,
       r.legislatura_id                       AS legislatura,
       d.id_camara                            AS deputado_id,
       d.nome_parlamentar                     AS deputado_nome,
       m.sigla                                AS partido_fim_do_ano,
       m.uf                                   AS uf_fim_do_ano,
       round(r.gasto_liquido / 100.0, 2)      AS gasto_liquido_reais,
       r.lancamentos,
       r.votacoes_em_exercicio,
       r.votos_registrados,
       r.votos_com_orientacao_partido,
       r.votos_fieis_ao_partido,
       r.votos_com_orientacao_governo,
       r.votos_alinhados_ao_governo,
       r.reunioes_como_membro,
       r.presencas_em_reunioes,
       r.proposicoes_apresentadas,
       r.proposicoes_transformadas
  FROM leitura.resumo_deputado r
  JOIN core.deputado d ON d.id = r.deputado_id
  LEFT JOIN LATERAL (
        SELECT p.sigla, dm.uf
          FROM core.deputado_mandato dm
          LEFT JOIN core.partido p ON p.id = dm.partido_id
         WHERE dm.deputado_id = r.deputado_id AND dm.inicio <= make_date(r.ano, 12, 31)
         ORDER BY dm.inicio DESC
         LIMIT 1) m ON true
 WHERE r.ano = {ano}
 ORDER BY d.id_camara
