-- =====================================================================================================
-- V1 — Esquema inicial do NexoPúblico
--
-- Três esquemas (ver docs/arquitetura.md e docs/relatorio-api-camara-modelagem.pdf):
--   controle  de onde veio cada dado e até onde a sincronização chegou
--   core      dados normalizados: a fonte da aplicação
--   leitura   resumos prontos para as pesquisas, recalculados após cada carga
--
-- Convenções:
--   * Toda entidade vinda da Câmara tem id interno (PK) + id_camara (UNIQUE): outra fonte não colide.
--   * Origem por carga: a entidade raiz guarda carga_id; as filhas (votos, tramitações...) herdam dela.
--   * Valores em dinheiro em CENTAVOS (integer/bigint): menor e exato.
--   * Textos repetidos viram tabelas de domínio com id smallint.
--   * Datas/horas da Câmara são horário de Brasília sem fuso -> timestamp; controle usa timestamptz.
--   * Tabelas grandes particionadas: voto por legislatura, despesa por ano.
--
-- Fora desta versão (próximas migrações): blocos, lideranças, Mesa, grupos, discursos, ocupações.
-- =====================================================================================================

CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;

CREATE SCHEMA controle;
CREATE SCHEMA core;
CREATE SCHEMA leitura;

-- -----------------------------------------------------------------------------------------------------
-- Busca textual
-- -----------------------------------------------------------------------------------------------------

-- unaccent() não é IMMUTABLE e não pode ser usado em índice; este wrapper fixa o dicionário e pode.
CREATE FUNCTION core.normalizar(texto text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
AS $$ SELECT lower(public.unaccent('public.unaccent'::regdictionary, texto)) $$;

-- Português sem acento: "educacao" encontra "educação" e vice-versa.
CREATE TEXT SEARCH CONFIGURATION core.portugues (COPY = pg_catalog.portuguese);
ALTER TEXT SEARCH CONFIGURATION core.portugues
    ALTER MAPPING FOR hword, hword_part, word WITH public.unaccent, portuguese_stem;

-- =====================================================================================================
-- CONTROLE
-- =====================================================================================================

CREATE TABLE controle.carga (
    id                 integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fonte              text        NOT NULL CHECK (fonte IN ('ARQUIVO_ANUAL', 'API', 'SOB_DEMANDA')),
    recurso            text        NOT NULL,              -- 'votacoes', 'despesas', 'proposicoes'...
    origem             text        NOT NULL,              -- URL do arquivo ou endpoint chamado
    versao_api         text        NOT NULL DEFAULT 'v2',
    versao_mapeamento  smallint    NOT NULL,              -- versão do nosso conversor Raw -> modelo
    referencia_inicio  date,                              -- período coberto pela carga
    referencia_fim     date,
    hash_conteudo      bytea,                             -- sha-256 do arquivo: evita reimportar igual
    arquivo_bruto      text,                              -- caminho do bruto compactado, fora do banco
    status             text        NOT NULL DEFAULT 'EM_ANDAMENTO'
                                   CHECK (status IN ('EM_ANDAMENTO', 'CONCLUIDA', 'FALHOU')),
    iniciada_em        timestamptz NOT NULL DEFAULT now(),
    concluida_em       timestamptz,
    linhas_lidas       integer,
    linhas_gravadas    integer,
    erro               text
);
CREATE INDEX carga_recurso_idx ON controle.carga (recurso, iniciada_em DESC);

CREATE TABLE controle.sync_estado (
    recurso            text        PRIMARY KEY,
    sincronizado_ate   timestamptz NOT NULL,
    ultima_carga_id    integer     REFERENCES controle.carga (id)
);

CREATE TABLE controle.fila_sob_demanda (
    id                 bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recurso            text        NOT NULL,              -- 'proposicao', 'votacao'...
    id_externo         text        NOT NULL,              -- id na Câmara
    status             text        NOT NULL DEFAULT 'PENDENTE'
                                   CHECK (status IN ('PENDENTE', 'PROCESSANDO', 'CONCLUIDO', 'FALHOU')),
    tentativas         smallint    NOT NULL DEFAULT 0,
    solicitado_em      timestamptz NOT NULL DEFAULT now(),
    processado_em      timestamptz,
    carga_id           integer     REFERENCES controle.carga (id),
    erro               text
);
-- Deduplicação: um mesmo item só pode estar uma vez na fila enquanto não for resolvido.
CREATE UNIQUE INDEX fila_pendente_uk ON controle.fila_sob_demanda (recurso, id_externo)
    WHERE status IN ('PENDENTE', 'PROCESSANDO');

-- =====================================================================================================
-- CORE — domínios
-- =====================================================================================================

CREATE TABLE core.uf (
    sigla  char(2) PRIMARY KEY,
    nome   text    NOT NULL
);
INSERT INTO core.uf (sigla, nome) VALUES
    ('AC', 'Acre'), ('AL', 'Alagoas'), ('AP', 'Amapá'), ('AM', 'Amazonas'), ('BA', 'Bahia'),
    ('CE', 'Ceará'), ('DF', 'Distrito Federal'), ('ES', 'Espírito Santo'), ('GO', 'Goiás'),
    ('MA', 'Maranhão'), ('MT', 'Mato Grosso'), ('MS', 'Mato Grosso do Sul'), ('MG', 'Minas Gerais'),
    ('PA', 'Pará'), ('PB', 'Paraíba'), ('PR', 'Paraná'), ('PE', 'Pernambuco'), ('PI', 'Piauí'),
    ('RJ', 'Rio de Janeiro'), ('RN', 'Rio Grande do Norte'), ('RS', 'Rio Grande do Sul'),
    ('RO', 'Rondônia'), ('RR', 'Roraima'), ('SC', 'Santa Catarina'), ('SP', 'São Paulo'),
    ('SE', 'Sergipe'), ('TO', 'Tocantins');

-- Opções de voto e de orientação compartilham a mesma tabela (orientação também pode ser "Liberado").
CREATE TABLE core.opcao_voto (
    id    smallint PRIMARY KEY,
    nome  text     NOT NULL UNIQUE                         -- texto exatamente como vem da Câmara
);
INSERT INTO core.opcao_voto (id, nome) VALUES
    (1, 'Sim'), (2, 'Não'), (3, 'Abstenção'), (4, 'Obstrução'), (5, 'Artigo 17'), (6, 'Liberado');

CREATE TABLE core.tipo_despesa (
    id    smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome  text     NOT NULL UNIQUE
);

CREATE TABLE core.tipo_proposicao (
    id          smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cod_camara  integer  NOT NULL UNIQUE,
    sigla       text     NOT NULL,                         -- PL, PEC, REQ... (não única na Câmara)
    nome        text     NOT NULL,
    pode_virar_norma boolean NOT NULL DEFAULT false        -- base da taxa de transformação em lei
);
CREATE INDEX tipo_proposicao_sigla_idx ON core.tipo_proposicao (sigla);

CREATE TABLE core.situacao_proposicao (
    id          smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cod_camara  integer  NOT NULL UNIQUE,
    nome        text     NOT NULL
);

CREATE TABLE core.tipo_tramitacao (
    id          smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cod_camara  text     NOT NULL UNIQUE,                  -- a Câmara usa texto ("100", "1020"...)
    nome        text     NOT NULL
);

CREATE TABLE core.tipo_autor (
    id          smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cod_camara  integer  NOT NULL UNIQUE,
    nome        text     NOT NULL
);

CREATE TABLE core.tipo_orgao (
    id          smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cod_camara  integer  NOT NULL UNIQUE,
    nome        text     NOT NULL
);

-- Eventos só trazem texto (descricaoTipo, situacao); os ids são nossos.
CREATE TABLE core.tipo_evento (
    id    smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome  text     NOT NULL UNIQUE
);
CREATE TABLE core.situacao_evento (
    id    smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome  text     NOT NULL UNIQUE
);

CREATE TABLE core.tema (
    id          smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cod_camara  integer  NOT NULL UNIQUE,
    nome        text     NOT NULL
);

-- =====================================================================================================
-- CORE — dimensões
-- =====================================================================================================

-- Legislatura usa o próprio número como chave: é um conceito compartilhado com o Senado.
CREATE TABLE core.legislatura (
    id           smallint PRIMARY KEY,                     -- 57
    data_inicio  date     NOT NULL,
    data_fim     date     NOT NULL
);

CREATE TABLE core.partido (
    id                smallint    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_camara         integer     NOT NULL UNIQUE,
    sigla             text        NOT NULL,                -- não única no tempo
    nome              text        NOT NULL,
    numero_eleitoral  smallint,
    url_logo          text,
    situacao          text,                                -- Ativo, Extinto...
    carga_id          integer     NOT NULL REFERENCES controle.carga (id),
    atualizado_em     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX partido_sigla_idx ON core.partido (sigla);

CREATE TABLE core.deputado (
    id                    integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_camara             integer     NOT NULL UNIQUE,
    nome_parlamentar      text        NOT NULL,
    nome_civil            text,
    sexo                  char(1)     CHECK (sexo IN ('M', 'F')),
    data_nascimento       date,
    data_falecimento      date,
    uf_nascimento         char(2)     REFERENCES core.uf (sigla),
    municipio_nascimento  text,
    escolaridade          text,
    email                 text,                            -- e-mail do gabinete
    url_website           text,
    redes_sociais         text[],
    hash_conteudo         bigint,                          -- pula atualização quando nada mudou
    carga_id              integer     NOT NULL REFERENCES controle.carga (id),
    atualizado_em         timestamptz NOT NULL DEFAULT now()
);
-- Busca por nome tolerante a erros e acentos.
CREATE INDEX deputado_nome_trgm_idx ON core.deputado
    USING gin (core.normalizar(nome_parlamentar) gin_trgm_ops);
CREATE INDEX deputado_nome_civil_trgm_idx ON core.deputado
    USING gin (core.normalizar(nome_civil) gin_trgm_ops);

-- Situação do deputado com vigência: partido, UF e situação em cada período.
-- Base de "quem era X em tal data", da presença (só conta em exercício) e da fidelidade partidária.
CREATE TABLE core.deputado_mandato (
    id                  integer  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    deputado_id         integer  NOT NULL REFERENCES core.deputado (id),
    legislatura_id      smallint NOT NULL REFERENCES core.legislatura (id),
    partido_id          smallint REFERENCES core.partido (id),
    uf                  char(2)  NOT NULL REFERENCES core.uf (sigla),
    nome_eleitoral      text,
    situacao            text     NOT NULL,                 -- Exercício, Licença, Suplência...
    condicao_eleitoral  text,                              -- Titular, Suplente
    inicio              date     NOT NULL,
    fim                 date,                              -- null = vigente
    CHECK (fim IS NULL OR fim >= inicio)
);
CREATE INDEX deputado_mandato_deputado_idx ON core.deputado_mandato (deputado_id, inicio);
CREATE INDEX deputado_mandato_filtro_idx ON core.deputado_mandato (legislatura_id, partido_id, uf);

CREATE TABLE core.orgao (
    id               integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_camara        integer     NOT NULL UNIQUE,
    sigla            text        NOT NULL,
    nome             text        NOT NULL,
    apelido          text,
    tipo_orgao_id    smallint    REFERENCES core.tipo_orgao (id),
    nome_publicacao  text,
    data_inicio      date,
    data_fim         date,
    carga_id         integer     NOT NULL REFERENCES controle.carga (id),
    atualizado_em    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX orgao_sigla_idx ON core.orgao (sigla);

CREATE TABLE core.membro_orgao (
    orgao_id     integer NOT NULL REFERENCES core.orgao (id),
    deputado_id  integer NOT NULL REFERENCES core.deputado (id),
    titulo       text    NOT NULL,                         -- Presidente, Titular, Suplente...
    inicio       date    NOT NULL,
    fim          date,
    PRIMARY KEY (orgao_id, deputado_id, inicio, titulo)
);
CREATE INDEX membro_orgao_deputado_idx ON core.membro_orgao (deputado_id);

CREATE TABLE core.fornecedor (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cnpj_cpf   text    NOT NULL UNIQUE,                    -- só dígitos
    nome       text    NOT NULL
);
CREATE INDEX fornecedor_nome_trgm_idx ON core.fornecedor USING gin (core.normalizar(nome) gin_trgm_ops);

CREATE TABLE core.frente (
    id              integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_camara       integer     NOT NULL UNIQUE,
    titulo          text        NOT NULL,
    legislatura_id  smallint    NOT NULL REFERENCES core.legislatura (id),
    coordenador_id  integer     REFERENCES core.deputado (id),
    situacao        text,
    url_documento   text,
    carga_id        integer     NOT NULL REFERENCES controle.carga (id),
    atualizado_em   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX frente_titulo_trgm_idx ON core.frente USING gin (core.normalizar(titulo) gin_trgm_ops);

CREATE TABLE core.membro_frente (
    frente_id    integer NOT NULL REFERENCES core.frente (id),
    deputado_id  integer NOT NULL REFERENCES core.deputado (id),
    titulo       text    NOT NULL,                         -- Coordenador, Membro...
    PRIMARY KEY (frente_id, deputado_id)
);
CREATE INDEX membro_frente_deputado_idx ON core.membro_frente (deputado_id);

-- =====================================================================================================
-- CORE — proposições
-- =====================================================================================================

CREATE TABLE core.proposicao (
    id                       integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_camara                integer     NOT NULL UNIQUE,
    tipo_proposicao_id       smallint    NOT NULL REFERENCES core.tipo_proposicao (id),
    numero                   integer     NOT NULL,
    ano                      smallint    NOT NULL,
    ementa                   text        NOT NULL,
    keywords                 text,
    data_apresentacao        timestamp   NOT NULL,
    proposicao_principal_id  integer     REFERENCES core.proposicao (id),
    -- Estado atual, copiado da última tramitação para filtrar sem juntar com core.tramitacao.
    situacao_id              smallint    REFERENCES core.situacao_proposicao (id),
    orgao_atual_id           integer     REFERENCES core.orgao (id),
    ultima_tramitacao_em     timestamp,
    url_inteiro_teor         text,
    busca                    tsvector    GENERATED ALWAYS AS (
                                 to_tsvector('core.portugues',
                                             coalesce(ementa, '') || ' ' || coalesce(keywords, ''))
                             ) STORED,
    hash_conteudo            bigint,
    carga_id                 integer     NOT NULL REFERENCES controle.carga (id),
    atualizado_em            timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX proposicao_busca_idx ON core.proposicao USING gin (busca);
CREATE INDEX proposicao_identificacao_idx ON core.proposicao (tipo_proposicao_id, ano, numero);
CREATE INDEX proposicao_situacao_idx ON core.proposicao (situacao_id, orgao_atual_id);
CREATE INDEX proposicao_apresentacao_idx ON core.proposicao (data_apresentacao);
CREATE INDEX proposicao_ultima_tramitacao_idx ON core.proposicao (ultima_tramitacao_em);

-- Histórico da proposição; só inserção. Origem herdada da proposição.
CREATE TABLE core.tramitacao (
    proposicao_id       integer   NOT NULL REFERENCES core.proposicao (id) ON DELETE CASCADE,
    sequencia           integer   NOT NULL,
    data_hora           timestamp NOT NULL,
    orgao_id            integer   REFERENCES core.orgao (id),
    tipo_tramitacao_id  smallint  REFERENCES core.tipo_tramitacao (id),
    situacao_id         smallint  REFERENCES core.situacao_proposicao (id),
    relator_id          integer   REFERENCES core.deputado (id),
    regime              text,
    despacho            text,
    PRIMARY KEY (proposicao_id, sequencia)
);
-- Gargalos: quanto tempo as proposições passam em cada órgão.
CREATE INDEX tramitacao_orgao_idx ON core.tramitacao (orgao_id, data_hora);

CREATE TABLE core.autoria (
    proposicao_id   integer  NOT NULL REFERENCES core.proposicao (id) ON DELETE CASCADE,
    ordem           smallint NOT NULL,                     -- ordemAssinatura
    deputado_id     integer  REFERENCES core.deputado (id),
    orgao_id        integer  REFERENCES core.orgao (id),
    nome            text     NOT NULL,                     -- sempre preenchido (autores externos só têm nome)
    tipo_autor_id   smallint REFERENCES core.tipo_autor (id),
    proponente      boolean  NOT NULL,
    PRIMARY KEY (proposicao_id, ordem)
);
CREATE INDEX autoria_deputado_idx ON core.autoria (deputado_id) WHERE deputado_id IS NOT NULL;

CREATE TABLE core.proposicao_tema (
    proposicao_id  integer  NOT NULL REFERENCES core.proposicao (id) ON DELETE CASCADE,
    tema_id        smallint NOT NULL REFERENCES core.tema (id),
    relevancia     smallint,
    PRIMARY KEY (proposicao_id, tema_id)
);
CREATE INDEX proposicao_tema_tema_idx ON core.proposicao_tema (tema_id);

-- =====================================================================================================
-- CORE — eventos e presença
-- =====================================================================================================

CREATE TABLE core.evento (
    id                  integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_camara           integer     NOT NULL UNIQUE,
    data_hora_inicio    timestamp   NOT NULL,
    data_hora_fim       timestamp,
    tipo_evento_id      smallint    REFERENCES core.tipo_evento (id),
    situacao_evento_id  smallint    REFERENCES core.situacao_evento (id),
    descricao           text,
    local               text,
    url_registro        text,
    carga_id            integer     NOT NULL REFERENCES controle.carga (id),
    atualizado_em       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX evento_inicio_idx ON core.evento (data_hora_inicio);

CREATE TABLE core.evento_orgao (
    evento_id  integer NOT NULL REFERENCES core.evento (id) ON DELETE CASCADE,
    orgao_id   integer NOT NULL REFERENCES core.orgao (id),
    PRIMARY KEY (evento_id, orgao_id)
);
CREATE INDEX evento_orgao_orgao_idx ON core.evento_orgao (orgao_id);

-- Presença registrada em eventos já ocorridos. Origem herdada do evento.
CREATE TABLE core.presenca_evento (
    evento_id    integer NOT NULL REFERENCES core.evento (id) ON DELETE CASCADE,
    deputado_id  integer NOT NULL REFERENCES core.deputado (id),
    PRIMARY KEY (evento_id, deputado_id)
);
CREATE INDEX presenca_evento_deputado_idx ON core.presenca_evento (deputado_id);

-- =====================================================================================================
-- CORE — votações
-- =====================================================================================================

CREATE TABLE core.votacao (
    id                    integer   GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_camara             text      NOT NULL UNIQUE,       -- '2313792-92'
    legislatura_id        smallint  NOT NULL REFERENCES core.legislatura (id),
    data                  date      NOT NULL,
    data_hora_registro    timestamp,
    orgao_id              integer   NOT NULL REFERENCES core.orgao (id),
    evento_id             integer   REFERENCES core.evento (id),
    proposicao_objeto_id  integer   REFERENCES core.proposicao (id),
    descricao             text,
    aprovacao             boolean,                         -- null quando não se aplica
    nominal               boolean   NOT NULL DEFAULT false, -- tem votos individuais registrados
    carga_id              integer   NOT NULL REFERENCES controle.carga (id)
);
CREATE INDEX votacao_data_idx ON core.votacao (data);
CREATE INDEX votacao_orgao_idx ON core.votacao (orgao_id, data);
CREATE INDEX votacao_proposicao_idx ON core.votacao (proposicao_objeto_id);

CREATE TABLE core.votacao_proposicao (
    votacao_id     integer  NOT NULL REFERENCES core.votacao (id) ON DELETE CASCADE,
    proposicao_id  integer  NOT NULL REFERENCES core.proposicao (id),
    papel          smallint NOT NULL CHECK (papel IN (1, 2)),  -- 1 = afetada, 2 = objeto possível
    PRIMARY KEY (votacao_id, proposicao_id, papel)
);
CREATE INDEX votacao_proposicao_proposicao_idx ON core.votacao_proposicao (proposicao_id);

-- Maior tabela do projeto: ~116 mil linhas por ano, ~40 bytes cada. Sem colunas de origem:
-- herda da votação. partido_id = partido do deputado NA DATA do voto (evita junção por vigência).
CREATE TABLE core.voto (
    legislatura_id  smallint NOT NULL,
    votacao_id      integer  NOT NULL REFERENCES core.votacao (id) ON DELETE CASCADE,
    deputado_id     integer  NOT NULL REFERENCES core.deputado (id),
    partido_id      smallint REFERENCES core.partido (id),
    opcao_voto_id   smallint NOT NULL REFERENCES core.opcao_voto (id),
    PRIMARY KEY (legislatura_id, votacao_id, deputado_id)
) PARTITION BY LIST (legislatura_id);

CREATE TABLE core.voto_l56 PARTITION OF core.voto FOR VALUES IN (56);
CREATE TABLE core.voto_l57 PARTITION OF core.voto FOR VALUES IN (57);
CREATE TABLE core.voto_l58 PARTITION OF core.voto FOR VALUES IN (58);
CREATE TABLE core.voto_outras PARTITION OF core.voto DEFAULT;
CREATE INDEX voto_deputado_idx ON core.voto (deputado_id, legislatura_id);

CREATE TABLE core.orientacao (
    votacao_id      integer  NOT NULL REFERENCES core.votacao (id) ON DELETE CASCADE,
    sigla           text     NOT NULL,                     -- partido, bloco, Governo, Maioria...
    tipo_lideranca  char(1)  NOT NULL CHECK (tipo_lideranca IN ('P', 'B')),
    partido_id      smallint REFERENCES core.partido (id), -- só quando tipo_lideranca = 'P'
    opcao_voto_id   smallint NOT NULL REFERENCES core.opcao_voto (id),
    PRIMARY KEY (votacao_id, sigla)
);
CREATE INDEX orientacao_partido_idx ON core.orientacao (partido_id) WHERE partido_id IS NOT NULL;

-- =====================================================================================================
-- CORE — despesas (cota parlamentar)
-- =====================================================================================================

-- ~233 mil linhas por ano. Particionada por ano: a recarga de um ano troca só a sua partição.
CREATE TABLE core.despesa (
    id                bigint   GENERATED ALWAYS AS IDENTITY,
    ano               smallint NOT NULL,
    mes               smallint NOT NULL CHECK (mes BETWEEN 1 AND 12),
    deputado_id       integer  NOT NULL REFERENCES core.deputado (id),
    partido_id        smallint REFERENCES core.partido (id),  -- partido na data da despesa
    uf                char(2)  REFERENCES core.uf (sigla),
    tipo_despesa_id   smallint NOT NULL REFERENCES core.tipo_despesa (id),
    fornecedor_id     integer  REFERENCES core.fornecedor (id),
    data_documento    date,
    num_documento     text,
    valor_documento   integer  NOT NULL,                   -- centavos
    valor_glosa       integer  NOT NULL DEFAULT 0,         -- centavos
    valor_liquido     integer  NOT NULL,                   -- centavos
    parcela           smallint NOT NULL DEFAULT 0,
    url_documento     text,
    carga_id          integer  NOT NULL REFERENCES controle.carga (id),
    PRIMARY KEY (ano, id)
) PARTITION BY RANGE (ano);

CREATE TABLE core.despesa_2019 PARTITION OF core.despesa FOR VALUES FROM (2019) TO (2020);
CREATE TABLE core.despesa_2020 PARTITION OF core.despesa FOR VALUES FROM (2020) TO (2021);
CREATE TABLE core.despesa_2021 PARTITION OF core.despesa FOR VALUES FROM (2021) TO (2022);
CREATE TABLE core.despesa_2022 PARTITION OF core.despesa FOR VALUES FROM (2022) TO (2023);
CREATE TABLE core.despesa_2023 PARTITION OF core.despesa FOR VALUES FROM (2023) TO (2024);
CREATE TABLE core.despesa_2024 PARTITION OF core.despesa FOR VALUES FROM (2024) TO (2025);
CREATE TABLE core.despesa_2025 PARTITION OF core.despesa FOR VALUES FROM (2025) TO (2026);
CREATE TABLE core.despesa_2026 PARTITION OF core.despesa FOR VALUES FROM (2026) TO (2027);
CREATE TABLE core.despesa_2027 PARTITION OF core.despesa FOR VALUES FROM (2027) TO (2028);
CREATE TABLE core.despesa_outras PARTITION OF core.despesa DEFAULT;

CREATE INDEX despesa_deputado_idx ON core.despesa (deputado_id, ano, mes);
CREATE INDEX despesa_fornecedor_idx ON core.despesa (fornecedor_id);
CREATE INDEX despesa_tipo_idx ON core.despesa (tipo_despesa_id, ano);
CREATE INDEX despesa_partido_uf_idx ON core.despesa (ano, partido_id, uf);

-- =====================================================================================================
-- LEITURA — resumos (recalculados pelo job de carga; nunca escritos por requisição)
--
-- Guardam CONTAGENS, não percentuais: somar anos ou deputados continua correto
-- (percentual = soma dos numeradores / soma dos denominadores).
-- =====================================================================================================

CREATE TABLE leitura.resumo_deputado (
    deputado_id                    integer  NOT NULL REFERENCES core.deputado (id),
    ano                            smallint NOT NULL,
    legislatura_id                 smallint NOT NULL REFERENCES core.legislatura (id),
    -- gastos
    gasto_liquido                  bigint   NOT NULL DEFAULT 0,  -- centavos
    lancamentos                    integer  NOT NULL DEFAULT 0,
    -- presença em votações nominais (denominador: votações ocorridas em exercício)
    votacoes_em_exercicio          integer  NOT NULL DEFAULT 0,
    votos_registrados              integer  NOT NULL DEFAULT 0,
    -- fidelidade partidária e alinhamento com o governo (só votações com orientação Sim/Não)
    votos_com_orientacao_partido   integer  NOT NULL DEFAULT 0,
    votos_fieis_ao_partido         integer  NOT NULL DEFAULT 0,
    votos_com_orientacao_governo   integer  NOT NULL DEFAULT 0,
    votos_alinhados_ao_governo     integer  NOT NULL DEFAULT 0,
    -- presença em reuniões dos órgãos de que é membro
    reunioes_como_membro           integer  NOT NULL DEFAULT 0,
    presencas_em_reunioes          integer  NOT NULL DEFAULT 0,
    -- produção legislativa
    proposicoes_apresentadas       integer  NOT NULL DEFAULT 0,
    proposicoes_transformadas      integer  NOT NULL DEFAULT 0,
    calculado_em                   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (deputado_id, ano)
);
CREATE INDEX resumo_deputado_legislatura_idx ON leitura.resumo_deputado (legislatura_id, ano);

-- Base dos rankings e séries de gastos. partido_id e uf da data da despesa, para filtrar sem junção.
CREATE TABLE leitura.gasto_mensal (
    ano              smallint NOT NULL,
    mes              smallint NOT NULL,
    deputado_id      integer  NOT NULL REFERENCES core.deputado (id),
    tipo_despesa_id  smallint NOT NULL REFERENCES core.tipo_despesa (id),
    partido_id       smallint REFERENCES core.partido (id),
    uf               char(2)  REFERENCES core.uf (sigla),
    total_liquido    bigint   NOT NULL,                    -- centavos
    lancamentos      integer  NOT NULL,
    PRIMARY KEY (ano, mes, deputado_id, tipo_despesa_id)
);
CREATE INDEX gasto_mensal_partido_idx ON leitura.gasto_mensal (ano, partido_id);
CREATE INDEX gasto_mensal_uf_idx ON leitura.gasto_mensal (ano, uf);
CREATE INDEX gasto_mensal_deputado_idx ON leitura.gasto_mensal (deputado_id, ano);

-- Estatísticas por categoria e ano: base de "acima do padrão" (z-score robusto com mediana e MAD).
CREATE TABLE leitura.estatistica_categoria (
    ano              smallint NOT NULL,
    tipo_despesa_id  smallint NOT NULL REFERENCES core.tipo_despesa (id),
    lancamentos      integer  NOT NULL,
    mediana          integer  NOT NULL,                    -- centavos
    mad              integer  NOT NULL,                    -- desvio absoluto mediano, centavos
    p90              integer  NOT NULL,                    -- centavos
    PRIMARY KEY (ano, tipo_despesa_id)
);

-- Placar de cada partido em cada votação, com a orientação: coesão (Rice) e dissidência sem varrer votos.
CREATE TABLE leitura.votacao_partido (
    votacao_id     integer  NOT NULL REFERENCES core.votacao (id) ON DELETE CASCADE,
    partido_id     smallint NOT NULL REFERENCES core.partido (id),
    sim            smallint NOT NULL DEFAULT 0,
    nao            smallint NOT NULL DEFAULT 0,
    abstencao      smallint NOT NULL DEFAULT 0,
    obstrucao      smallint NOT NULL DEFAULT 0,
    orientacao_id  smallint REFERENCES core.opcao_voto (id),
    PRIMARY KEY (votacao_id, partido_id)
);
CREATE INDEX votacao_partido_partido_idx ON leitura.votacao_partido (partido_id);
