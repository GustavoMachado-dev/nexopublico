-- =====================================================================================================
-- Base dos testes de integração (carregada por CargaDeTeste). Dados FICTÍCIOS: deputados, partidos e
-- proposições inventados. Frentes e despesas não estão aqui: entram pelos arquivos de arquivos-camara/,
-- pelo caminho real de ingestão.
--
-- Legislatura 57, ano 2024. Cinco deputados em três partidos:
--   10001 João Ação     PAB/SP  (era MDN até 2023)  vota Sim sempre
--   10002 Maria Souza   PAB/SP                      vota Não nas votações múltiplas de 5 (diverge do PAB)
--   10003 Carlos Lima   PCD/RJ                      vota Não sempre
--   10004 Ana Pereira   PCD/MG                      vota Sim nas múltiplas de 7 (diverge do PCD)
--   10005 Pedro Alves   MDN/BA                      Sim nas pares, Não nas ímpares; ausente nas múltiplas de 6
-- 35 votações nominais no Plenário (50001-1 a 50001-35). Orientações: PAB Sim, PCD Não, MDN Liberado,
-- Governo Sim. Mais uma votação simbólica na comissão.
-- =====================================================================================================

INSERT INTO controle.carga (fonte, recurso, origem, versao_mapeamento, status, concluida_em)
VALUES ('ARQUIVO_ANUAL', 'base_de_teste', 'classpath:fixtures/base.sql', 1, 'CONCLUIDA', now());

INSERT INTO core.legislatura (id, data_inicio, data_fim) VALUES
    (56, '2019-02-01', '2023-01-31'),
    (57, '2023-02-01', '2027-01-31');

-- -----------------------------------------------------------------------------------------------------
-- Domínios
-- -----------------------------------------------------------------------------------------------------

INSERT INTO core.tipo_orgao (cod_camara, nome) VALUES (2, 'Comissão Permanente'), (26, 'Plenário');
INSERT INTO core.tipo_proposicao (cod_camara, sigla, nome, pode_virar_norma) VALUES
    (139, 'PL', 'Projeto de Lei', true),
    (291, 'REQ', 'Requerimento', false);
INSERT INTO core.situacao_proposicao (cod_camara, nome) VALUES
    (1140, 'Aguardando Parecer do Relator'),
    (1150, 'Transformado em Norma Jurídica');
INSERT INTO core.tipo_tramitacao (cod_camara, nome) VALUES
    ('100', 'Apresentação de Proposição'),
    ('500', 'Recebimento');
INSERT INTO core.tipo_autor (cod_camara, nome) VALUES (10000, 'Deputado(a)');
INSERT INTO core.tema (cod_camara, nome) VALUES (46, 'Educação'), (48, 'Meio Ambiente e Desenvolvimento Sustentável');
INSERT INTO core.tipo_evento (nome) VALUES ('Reunião Deliberativa');
INSERT INTO core.situacao_evento (nome) VALUES ('Encerrada'), ('Cancelada');

-- -----------------------------------------------------------------------------------------------------
-- Partidos, deputados e mandatos
-- -----------------------------------------------------------------------------------------------------

INSERT INTO core.partido (id_camara, sigla, nome, numero_eleitoral, situacao, carga_id)
SELECT v.id_camara, v.sigla, v.nome, v.numero, 'Ativo', c.id
  FROM (VALUES (90001, 'PAB', 'Partido Alfa Brasileiro', 91),
               (90002, 'PCD', 'Partido do Centro Democrático', 92),
               (90003, 'MDN', 'Movimento Democrático Nacional', 93)) v(id_camara, sigla, nome, numero)
 CROSS JOIN controle.carga c WHERE c.recurso = 'base_de_teste';

INSERT INTO core.deputado (id_camara, nome_parlamentar, nome_civil, sexo, data_nascimento, uf_nascimento,
                           municipio_nascimento, escolaridade, email, legislatura_inicial, legislatura_final, carga_id)
SELECT v.id_camara, v.nome, v.civil, v.sexo, v.nascimento, v.uf, v.municipio, 'Superior',
       'dep.' || v.id_camara || '@exemplo.invalid', v.inicial, 57, c.id
  FROM (VALUES (10001, 'João Ação',   'João Ação da Silva',      'M', date '1970-05-10', 'SP', 'São Paulo',      56),
               (10002, 'Maria Souza', 'Maria Souza Ramos',       'F', date '1975-08-21', 'SP', 'Campinas',       57),
               (10003, 'Carlos Lima', 'Carlos Lima Ferreira',    'M', date '1968-01-30', 'RJ', 'Niterói',        57),
               (10004, 'Ana Pereira', 'Ana Pereira Gomes',       'F', date '1980-11-02', 'MG', 'Belo Horizonte', 57),
               (10005, 'Pedro Alves', 'Pedro Alves Nascimento',  'M', date '1965-03-14', 'BA', 'Salvador',       57))
       v(id_camara, nome, civil, sexo, nascimento, uf, municipio, inicial)
 CROSS JOIN controle.carga c WHERE c.recurso = 'base_de_teste';

-- A legislatura 56 está encerrada: como na Câmara, o registro mais recente de quem a concluiu fica em
-- 'Fim de Mandato' (não 'Exercício'). A 57 está em curso, em 'Exercício'.
INSERT INTO core.deputado_mandato (deputado_id, legislatura_id, partido_id, uf, situacao, condicao_eleitoral, inicio, fim)
SELECT d.id, v.legislatura, p.id, v.uf,
       CASE WHEN v.legislatura = 56 AND v.fim IS NOT NULL THEN 'Fim de Mandato' ELSE 'Exercício' END,
       'Titular', v.inicio, v.fim
  FROM (VALUES (10001, 56, 'MDN', 'SP', date '2019-02-01', date '2023-01-31'),
               (10001, 57, 'MDN', 'SP', date '2023-02-01', date '2023-12-31'),
               (10001, 57, 'PAB', 'SP', date '2024-01-01', NULL),
               (10002, 57, 'PAB', 'SP', date '2023-02-01', NULL),
               (10003, 57, 'PCD', 'RJ', date '2023-02-01', NULL),
               (10004, 57, 'PCD', 'MG', date '2023-02-01', NULL),
               (10005, 57, 'MDN', 'BA', date '2023-02-01', NULL)) v(deputado, legislatura, sigla, uf, inicio, fim)
  JOIN core.deputado d ON d.id_camara = v.deputado
  JOIN core.partido p  ON p.sigla = v.sigla;

-- -----------------------------------------------------------------------------------------------------
-- Órgãos: o Plenário (id 180 na Câmara, usado nos cálculos) e uma comissão
-- -----------------------------------------------------------------------------------------------------

INSERT INTO core.orgao (id_camara, sigla, nome, apelido, tipo_orgao_id, data_inicio, situacao, casa, carga_id)
SELECT v.id_camara, v.sigla, v.nome, v.apelido, t.id, v.inicio, 'Instalada', 'Câmara dos Deputados', c.id
  FROM (VALUES (180,  'PLEN', 'Plenário',              'Plenário', 26, date '1946-09-18'),
               (2001, 'CEDU', 'Comissão de Educação',  'Educação',  2, date '2004-03-03'))
       v(id_camara, sigla, nome, apelido, cod_tipo, inicio)
  JOIN core.tipo_orgao t ON t.cod_camara = v.cod_tipo
 CROSS JOIN controle.carga c WHERE c.recurso = 'base_de_teste';

INSERT INTO core.membro_orgao (orgao_id, deputado_id, titulo, inicio, fim)
SELECT o.id, d.id, v.titulo, v.inicio, v.fim
  FROM (VALUES (10001, 'Presidente', date '2023-03-01', NULL),
               (10002, 'Titular',    date '2023-03-01', NULL),
               (10003, 'Titular',    date '2023-03-01', date '2023-12-31')) v(deputado, titulo, inicio, fim)
  JOIN core.deputado d ON d.id_camara = v.deputado
  JOIN core.orgao o    ON o.id_camara = 2001;

-- -----------------------------------------------------------------------------------------------------
-- Proposições
-- -----------------------------------------------------------------------------------------------------

INSERT INTO core.proposicao (id_camara, tipo_proposicao_id, numero, ano, ementa, keywords, data_apresentacao,
                             situacao_id, orgao_atual_id, ultima_tramitacao_em, url_inteiro_teor, relator_atual_id,
                             regime, despacho_atual, carga_id)
SELECT v.id_camara, tp.id, v.numero, 2024, v.ementa, v.keywords, v.apresentacao, sp.id, o.id, v.ultima, v.url, r.id,
       v.regime, v.despacho, c.id
  FROM (VALUES (50001, 139, 100, 'Dispõe sobre a educação básica em tempo integral nas escolas públicas.',
                'educação, escola, tempo integral', timestamp '2024-02-10 10:00', 1140, 2001,
                timestamp '2024-03-01 15:00', 'https://exemplo.invalid/pl-100-2024.pdf', 10002,
                'Ordinário', 'Às Comissões de Educação e de Constituição e Justiça'),
               (50002, 139, 200, 'Institui o programa nacional de saneamento rural.', 'saneamento, água',
                timestamp '2024-04-05 11:00', 1150, 180, timestamp '2024-06-10 18:00', NULL, NULL, 'Urgência', NULL),
               (50003, 291, 300, 'Requer audiência pública sobre a merenda escolar.', NULL,
                timestamp '2024-05-02 09:00', 1140, 2001, timestamp '2024-05-02 09:00', NULL, NULL, NULL, NULL))
       v(id_camara, cod_tipo, numero, ementa, keywords, apresentacao, cod_situacao, orgao, ultima, url, relator,
         regime, despacho)
  JOIN core.tipo_proposicao tp     ON tp.cod_camara = v.cod_tipo
  JOIN core.situacao_proposicao sp ON sp.cod_camara = v.cod_situacao
  JOIN core.orgao o                ON o.id_camara = v.orgao
  LEFT JOIN core.deputado r        ON r.id_camara = v.relator
 CROSS JOIN controle.carga c WHERE c.recurso = 'base_de_teste';

INSERT INTO core.autoria (proposicao_id, ordem, deputado_id, nome, tipo_autor_id, proponente)
SELECT p.id, v.ordem, d.id, d.nome_parlamentar, ta.id, true
  FROM (VALUES (50001, 1, 10001), (50001, 2, 10002), (50002, 1, 10003), (50003, 1, 10001)) v(proposicao, ordem, deputado)
  JOIN core.proposicao p ON p.id_camara = v.proposicao
  JOIN core.deputado d   ON d.id_camara = v.deputado
  JOIN core.tipo_autor ta ON ta.cod_camara = 10000;

INSERT INTO core.proposicao_tema (proposicao_id, tema_id, relevancia)
SELECT p.id, t.id, 1
  FROM (VALUES (50001, 46), (50002, 48)) v(proposicao, tema)
  JOIN core.proposicao p ON p.id_camara = v.proposicao
  JOIN core.tema t       ON t.cod_camara = v.tema;

-- Passagens encerradas em 2024 (gargalos): PL 100 ficou 19 dias no Plenário; PL 200, 66 dias na CEDU.
INSERT INTO core.tramitacao (proposicao_id, sequencia, data_hora, orgao_id, tipo_tramitacao_id, situacao_id, relator_id,
                             despacho)
SELECT p.id, v.sequencia, v.data_hora, o.id, tt.id, sp.id, r.id, v.despacho
  FROM (VALUES (50001, 1, timestamp '2024-02-10 10:00', 180,  '100', 1140, NULL,  'Apresentação do Projeto de Lei.'),
               (50001, 2, timestamp '2024-03-01 15:00', 2001, '500', 1140, 10002, 'Recebimento pela CEDU.'),
               (50002, 1, timestamp '2024-04-05 11:00', 2001, '100', 1140, NULL,  'Apresentação do Projeto de Lei.'),
               (50002, 2, timestamp '2024-06-10 18:00', 180,  '500', 1150, NULL,  'Transformado na Lei nº 99.999.'),
               (50003, 1, timestamp '2024-05-02 09:00', 2001, '100', 1140, NULL,  'Apresentação do Requerimento.'))
       v(proposicao, sequencia, data_hora, orgao, tipo, situacao, relator, despacho)
  JOIN core.proposicao p           ON p.id_camara = v.proposicao
  JOIN core.orgao o                ON o.id_camara = v.orgao
  JOIN core.tipo_tramitacao tt     ON tt.cod_camara = v.tipo
  JOIN core.situacao_proposicao sp ON sp.cod_camara = v.situacao
  LEFT JOIN core.deputado r        ON r.id_camara = v.relator;

-- -----------------------------------------------------------------------------------------------------
-- Eventos da comissão: uma reunião realizada (só João Ação presente) e uma cancelada
-- -----------------------------------------------------------------------------------------------------

INSERT INTO core.evento (id_camara, data_hora_inicio, data_hora_fim, tipo_evento_id, situacao_evento_id, descricao,
                         local, carga_id)
SELECT v.id_camara, v.inicio, v.fim, te.id, se.id, v.descricao, 'Anexo II, Plenário 10', c.id
  FROM (VALUES (70001, timestamp '2024-03-12 10:00', timestamp '2024-03-12 12:00', 'Encerrada',
                'Reunião deliberativa da Comissão de Educação'),
               (70002, timestamp '2024-03-19 10:00', NULL, 'Cancelada', 'Reunião deliberativa cancelada'))
       v(id_camara, inicio, fim, situacao, descricao)
  JOIN core.tipo_evento te     ON te.nome = 'Reunião Deliberativa'
  JOIN core.situacao_evento se ON se.nome = v.situacao
 CROSS JOIN controle.carga c WHERE c.recurso = 'base_de_teste';

INSERT INTO core.evento_orgao (evento_id, orgao_id)
SELECT e.id, o.id FROM core.evento e JOIN core.orgao o ON o.id_camara = 2001;

INSERT INTO core.presenca_evento (evento_id, deputado_id)
SELECT e.id, d.id FROM core.evento e JOIN core.deputado d ON d.id_camara = 10001 WHERE e.id_camara = 70001;

-- -----------------------------------------------------------------------------------------------------
-- Votações
-- -----------------------------------------------------------------------------------------------------

INSERT INTO core.votacao (id_camara, legislatura_id, data, data_hora_registro, orgao_id, proposicao_objeto_id,
                          descricao, aprovacao, nominal, carga_id)
SELECT '50001-' || n, 57, date '2024-03-04' + n, timestamp '2024-03-04 18:00' + n * interval '1 day', o.id,
       (SELECT id FROM core.proposicao WHERE id_camara = CASE WHEN n = 1 THEN 50001 WHEN n = 2 THEN 50002 END),
       'Votação nominal de teste nº ' || n, true, true, c.id
  FROM generate_series(1, 35) n
  JOIN core.orgao o ON o.id_camara = 180
 CROSS JOIN controle.carga c WHERE c.recurso = 'base_de_teste';

INSERT INTO core.votacao (id_camara, legislatura_id, data, orgao_id, proposicao_objeto_id, descricao, aprovacao,
                          nominal, carga_id)
SELECT '50003-1', 57, date '2024-05-10', o.id, p.id, 'Aprovado o requerimento (votação simbólica).', true, false, c.id
  FROM core.orgao o
  JOIN core.proposicao p ON p.id_camara = 50003
 CROSS JOIN controle.carga c
 WHERE o.id_camara = 2001 AND c.recurso = 'base_de_teste';

INSERT INTO core.votacao_proposicao (votacao_id, proposicao_id, papel)
SELECT vt.id, vt.proposicao_objeto_id, 1 FROM core.votacao vt WHERE vt.proposicao_objeto_id IS NOT NULL;

-- Voto com o partido do deputado na data (opção 1 = Sim, 2 = Não).
INSERT INTO core.voto (legislatura_id, votacao_id, deputado_id, partido_id, opcao_voto_id)
SELECT 57, vt.id, d.id, m.partido_id,
       CASE d.id_camara
           WHEN 10001 THEN 1
           WHEN 10002 THEN CASE WHEN n % 5 = 0 THEN 2 ELSE 1 END
           WHEN 10003 THEN 2
           WHEN 10004 THEN CASE WHEN n % 7 = 0 THEN 1 ELSE 2 END
           ELSE CASE WHEN n % 2 = 0 THEN 1 ELSE 2 END
       END
  FROM generate_series(1, 35) n
  JOIN core.votacao vt ON vt.id_camara = '50001-' || n
  JOIN core.deputado d ON d.id_camara BETWEEN 10001 AND 10005
  JOIN core.deputado_mandato m ON m.deputado_id = d.id
                              AND vt.data BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date)
 WHERE NOT (d.id_camara = 10005 AND n % 6 = 0);

UPDATE core.votacao vt
   SET votos_sim = x.sim, votos_nao = x.nao, votos_outros = 0
  FROM (SELECT votacao_id, count(*) FILTER (WHERE opcao_voto_id = 1) AS sim,
               count(*) FILTER (WHERE opcao_voto_id = 2) AS nao
          FROM core.voto GROUP BY votacao_id) x
 WHERE x.votacao_id = vt.id;

-- Orientações (opção 6 = Liberado). tipo_lideranca: P = partido, B = bloco ou liderança (Governo).
INSERT INTO core.orientacao (votacao_id, sigla, tipo_lideranca, partido_id, opcao_voto_id)
SELECT vt.id, v.sigla, v.tipo, p.id, v.opcao
  FROM core.votacao vt
 CROSS JOIN (VALUES ('PAB', 'P', 1), ('PCD', 'P', 2), ('MDN', 'P', 6), ('Governo', 'B', 1)) v(sigla, tipo, opcao)
  LEFT JOIN core.partido p ON p.sigla = v.sigla AND v.tipo = 'P'
 WHERE vt.nominal;
