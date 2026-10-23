package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta.Metricas;
import br.dev.gfmachado.nexopublico.core.model.consulta.Refs;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class ConsultaDeputadosAdapter implements ConsultaDeputadosPorta {

    /** Partido, UF e situação do registro mais recente de cada deputado na legislatura. */
    static final String CTE_ATUAL = """
            atual AS (
                SELECT DISTINCT ON (m.deputado_id) m.deputado_id, m.partido_id, m.uf, m.situacao
                  FROM core.deputado_mandato m
                 WHERE m.legislatura_id = :leg
                 ORDER BY m.deputado_id, m.inicio DESC, m.id DESC
            )""";

    /** Métricas somadas sobre os anos da legislatura. */
    static final String CTE_METRICAS = """
            met AS (
                SELECT deputado_id,
                       sum(gasto_liquido) AS gasto, sum(lancamentos) AS lanc,
                       sum(votacoes_em_exercicio) AS vex, sum(votos_registrados) AS vreg,
                       sum(votos_com_orientacao_partido) AS op, sum(votos_fieis_ao_partido) AS fi,
                       sum(votos_com_orientacao_governo) AS og, sum(votos_alinhados_ao_governo) AS al,
                       sum(reunioes_como_membro) AS reu, sum(presencas_em_reunioes) AS preu,
                       sum(proposicoes_apresentadas) AS pa, sum(proposicoes_transformadas) AS pt
                  FROM leitura.resumo_deputado
                 WHERE legislatura_id = :leg
                 GROUP BY deputado_id
            )""";

    static final String COLUNAS_METRICAS = """
            COALESCE(met.gasto, 0) AS gasto, COALESCE(met.lanc, 0) AS lanc, COALESCE(met.vex, 0) AS vex,
            COALESCE(met.vreg, 0) AS vreg, COALESCE(met.op, 0) AS op, COALESCE(met.fi, 0) AS fi,
            COALESCE(met.og, 0) AS og, COALESCE(met.al, 0) AS al, COALESCE(met.reu, 0) AS reu,
            COALESCE(met.preu, 0) AS preu, COALESCE(met.pa, 0) AS pa, COALESCE(met.pt, 0) AS pt""";

    private static final Map<DeputadosConsulta.Ordem, String> ORDEM = Map.of(
            DeputadosConsulta.Ordem.NOME, "core.normalizar(d.nome_parlamentar)",
            DeputadosConsulta.Ordem.GASTO, "COALESCE(met.gasto, 0)",
            DeputadosConsulta.Ordem.PRESENCA, "met.vreg::float8 / NULLIF(met.vex, 0)",
            DeputadosConsulta.Ordem.FIDELIDADE, "met.fi::float8 / NULLIF(met.op, 0)",
            DeputadosConsulta.Ordem.ALINHAMENTO_GOVERNO, "met.al::float8 / NULLIF(met.og, 0)",
            DeputadosConsulta.Ordem.PROPOSICOES, "COALESCE(met.pa, 0)");

    private static final String FILTRO_LISTA = """
             WHERE (CAST(:nome AS text) IS NULL
                    OR core.normalizar(d.nome_parlamentar) LIKE '%' || core.normalizar(:nome) || '%'
                    OR core.normalizar(d.nome_civil) LIKE '%' || core.normalizar(:nome) || '%')
               AND (CAST(:partido AS text) IS NULL OR upper(p.sigla) = upper(:partido))
               AND (CAST(:uf AS text) IS NULL OR a.uf = upper(:uf))
               AND (CAST(:sexo AS text) IS NULL OR d.sexo = upper(:sexo))
               AND (CAST(:exercicio AS boolean) IS NULL OR (a.situacao = 'Exercício') = :exercicio)
            """;

    private final JdbcClient jdbc;

    public ConsultaDeputadosAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Pagina<DeputadosConsulta.Listagem> listar(DeputadosConsulta.Filtro f) {
        Map<String, Object> p = new HashMap<>();
        p.put("leg", f.legislatura());
        p.put("nome", vazioParaNull(f.nome()));
        p.put("partido", vazioParaNull(f.partido()));
        p.put("uf", vazioParaNull(f.uf()));
        p.put("sexo", vazioParaNull(f.sexo()));
        p.put("exercicio", f.emExercicio());
        String ctes = "WITH " + CTE_ATUAL + ", " + CTE_METRICAS;
        String deOnde = """
                 FROM atual a
                 JOIN core.deputado d ON d.id = a.deputado_id
                 LEFT JOIN core.partido p ON p.id = a.partido_id
                 LEFT JOIN met ON met.deputado_id = a.deputado_id
                """ + FILTRO_LISTA;

        long total = jdbc.sql(ctes + " SELECT count(*) " + deOnde).params(p).query(Long.class).single();
        String ordem = ORDEM.getOrDefault(f.ordem(), ORDEM.get(DeputadosConsulta.Ordem.NOME))
                + (f.decrescente() ? " DESC" : " ASC") + " NULLS LAST, d.nome_parlamentar";
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<DeputadosConsulta.Listagem> itens = jdbc.sql(ctes + """
                         SELECT d.id_camara, d.nome_parlamentar, p.sigla, a.uf, a.situacao,
                        """ + COLUNAS_METRICAS + deOnde + " ORDER BY " + ordem + " LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query((rs, i) -> new DeputadosConsulta.Listagem(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), metricas(rs), null))
                .list();
        return new Pagina<>(comGastoMensal(itens, f.legislatura()), f.pagina(), f.tamanho(), total);
    }

    /**
     * Gasto mês a mês do ano mais recente com dados na legislatura, só para os deputados da página (os cartões da
     * lista mostram a série num minigráfico).
     */
    private List<DeputadosConsulta.Listagem> comGastoMensal(List<DeputadosConsulta.Listagem> itens, int legislatura) {
        if (itens.isEmpty()) return itens;
        Integer ano = jdbc.sql("""
                        SELECT max(g.ano) FROM leitura.gasto_mensal g, core.legislatura l
                         WHERE l.id = :leg AND g.ano BETWEEN extract(year FROM l.data_inicio) AND extract(year FROM l.data_fim)
                        """).param("leg", legislatura).query(Integer.class).optional().orElse(null);
        if (ano == null) return itens;
        Map<Integer, long[]> porDeputado = new HashMap<>();
        jdbc.sql("""
                        SELECT d.id_camara, g.mes, sum(g.total_liquido)
                          FROM leitura.gasto_mensal g JOIN core.deputado d ON d.id = g.deputado_id
                         WHERE g.ano = :ano AND d.id_camara IN (:ids)
                         GROUP BY d.id_camara, g.mes
                        """)
                .param("ano", ano).param("ids", itens.stream().map(DeputadosConsulta.Listagem::id).toList())
                .query(rs -> {
                    porDeputado.computeIfAbsent(rs.getInt(1), k -> new long[12])[rs.getInt(2) - 1] = rs.getLong(3);
                });
        return itens.stream().map(l -> {
            long[] meses = porDeputado.get(l.id());
            return meses == null ? l : l.comGastoMensal(new DeputadosConsulta.GastoMensal(ano,
                    Arrays.stream(meses).boxed().toList()));
        }).toList();
    }

    @Override
    public DeputadosConsulta.Distribuicao distribuicao(int legislatura) {
        // Mesma base e mesmos filtros das medianas da Câmara (medianas): cada lista vem em ordem crescente.
        return jdbc.sql("WITH " + CTE_ATUAL + ", " + CTE_METRICAS + """
                        , base AS (SELECT met.* FROM atual a JOIN met ON met.deputado_id = a.deputado_id)
                        SELECT array_agg(gasto ORDER BY gasto) FILTER (WHERE lanc > 0),
                               array_agg(round(100.0 * vreg / vex, 1) ORDER BY 100.0 * vreg / vex) FILTER (WHERE vex > 0),
                               array_agg(round(100.0 * fi / op, 1) ORDER BY 100.0 * fi / op) FILTER (WHERE op > 0),
                               array_agg(round(100.0 * al / og, 1) ORDER BY 100.0 * al / og) FILTER (WHERE og > 0),
                               array_agg(round(100.0 * preu / reu, 1) ORDER BY 100.0 * preu / reu) FILTER (WHERE reu > 0),
                               array_agg(pa::numeric ORDER BY pa)
                          FROM base
                        """)
                .param("leg", legislatura)
                .query((rs, i) -> new DeputadosConsulta.Distribuicao(legislatura, longs(rs.getArray(1)),
                        doubles(rs.getArray(2)), doubles(rs.getArray(3)), doubles(rs.getArray(4)),
                        doubles(rs.getArray(5)), doubles(rs.getArray(6))))
                .single();
    }

    private static List<Long> longs(Array a) throws SQLException {
        if (a == null) return List.of();
        return Arrays.stream((Object[]) a.getArray()).map(o -> ((Number) o).longValue()).toList();
    }

    private static List<Double> doubles(Array a) throws SQLException {
        if (a == null) return List.of();
        return Arrays.stream((Object[]) a.getArray()).map(o -> ((Number) o).doubleValue()).toList();
    }

    @Override
    public Optional<DeputadosConsulta.Perfil> perfil(int id, Integer legislaturaPedida) {
        Optional<Integer> interno = jdbc.sql("SELECT id FROM core.deputado WHERE id_camara = :id").param("id", id)
                .query(Integer.class).optional();
        if (interno.isEmpty()) return Optional.empty();
        int dep = interno.get();

        DeputadosConsulta.Mandato atual = jdbc.sql("""
                        SELECT m.legislatura_id, p.sigla, p.id_camara, m.uf, m.situacao, m.condicao_eleitoral, m.inicio, m.fim
                          FROM core.deputado_mandato m LEFT JOIN core.partido p ON p.id = m.partido_id
                         WHERE m.deputado_id = :dep
                         ORDER BY m.inicio DESC, m.id DESC LIMIT 1
                        """)
                .param("dep", dep).query(ConsultaDeputadosAdapter::mandato).optional().orElse(null);
        int legislatura = legislaturaPedida != null ? legislaturaPedida
                : atual != null ? atual.legislatura()
                : jdbc.sql("SELECT max(id) FROM core.legislatura").query(Integer.class).single();

        Metricas metricas = jdbc.sql("WITH " + CTE_METRICAS + " SELECT " + COLUNAS_METRICAS
                        + " FROM (SELECT :dep AS deputado_id) x LEFT JOIN met ON met.deputado_id = x.deputado_id")
                .param("leg", legislatura).param("dep", dep)
                .query((rs, i) -> metricas(rs)).single();

        int frentes = jdbc.sql("""
                        SELECT count(*) FROM core.membro_frente mf JOIN core.frente f ON f.id = mf.frente_id
                         WHERE mf.deputado_id = :dep AND f.legislatura_id = :leg
                        """).param("dep", dep).param("leg", legislatura).query(Integer.class).single();
        int comissoes = jdbc.sql("""
                        SELECT count(DISTINCT orgao_id) FROM core.membro_orgao
                         WHERE deputado_id = :dep AND COALESCE(fim, 'infinity'::date) >= current_date
                        """).param("dep", dep).query(Integer.class).single();
        int relatorias = jdbc.sql("SELECT count(*) FROM core.proposicao WHERE relator_atual_id = :dep")
                .param("dep", dep).query(Integer.class).single();

        final DeputadosConsulta.Mandato mandato = atual;
        return jdbc.sql("""
                        SELECT id_camara, nome_parlamentar, nome_civil, sexo, data_nascimento, data_falecimento,
                               uf_nascimento, municipio_nascimento, email, url_website, redes_sociais,
                               legislatura_inicial, legislatura_final
                          FROM core.deputado WHERE id = :dep
                        """)
                .param("dep", dep)
                .query((rs, i) -> new DeputadosConsulta.Perfil(
                        rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getObject(5, LocalDate.class), rs.getObject(6, LocalDate.class), rs.getString(7),
                        rs.getString(8), rs.getString(9), rs.getString(10), lista(rs.getArray(11)),
                        inteiroOuNull(rs, 12), inteiroOuNull(rs, 13),
                        mandato, legislatura, metricas, frentes, comissoes, relatorias))
                .optional();
    }

    @Override
    public DeputadosConsulta.Medianas medianas(int legislatura, String partido) {
        return jdbc.sql("WITH " + CTE_ATUAL + ", " + CTE_METRICAS + """
                        , base AS (
                            SELECT met.* FROM atual a
                              JOIN met ON met.deputado_id = a.deputado_id
                              LEFT JOIN core.partido p ON p.id = a.partido_id
                             WHERE CAST(:partido AS text) IS NULL OR upper(p.sigla) = upper(:partido)
                        )
                        SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY gasto) FILTER (WHERE lanc > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * vreg / vex) FILTER (WHERE vex > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * fi / op) FILTER (WHERE op > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * al / og) FILTER (WHERE og > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * preu / reu) FILTER (WHERE reu > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY pa)
                          FROM base
                        """)
                .param("leg", legislatura)
                .param("partido", vazioParaNull(partido))
                .query((rs, i) -> new DeputadosConsulta.Medianas(
                        rs.getObject(1) == null ? null : Math.round(rs.getDouble(1)),
                        umaCasa(rs, 2), umaCasa(rs, 3), umaCasa(rs, 4), umaCasa(rs, 5), umaCasa(rs, 6)))
                .single();
    }

    @Override
    public Pagina<DeputadosConsulta.Voto> votos(DeputadosConsulta.FiltroVotos f) {
        Optional<Integer> interno = idInterno(f.deputadoId());
        if (interno.isEmpty()) return new Pagina<>(List.of(), f.pagina(), f.tamanho(), 0);
        Map<String, Object> p = new HashMap<>();
        p.put("dep", interno.get());
        p.put("ano", f.ano());
        p.put("divergencias", f.soDivergencias());
        // Votos do deputado primeiro (MATERIALIZED): com ORDER BY data + LIMIT, o planejador tenderia a
        // percorrer todas as votações pela data procurando as do deputado.
        String deOnde = """
                  FROM meus v
                  JOIN core.votacao vt     ON vt.id = v.votacao_id AND vt.legislatura_id = v.legislatura_id
                  JOIN core.orgao o        ON o.id = vt.orgao_id
                  JOIN core.opcao_voto ov  ON ov.id = v.opcao_voto_id
                  LEFT JOIN leitura.votacao_partido vp ON vp.votacao_id = vt.id AND vp.partido_id = v.partido_id
                  LEFT JOIN core.opcao_voto ovp ON ovp.id = vp.orientacao_id
                  LEFT JOIN core.orientacao og  ON og.votacao_id = vt.id AND og.sigla = 'Governo'
                  LEFT JOIN core.opcao_voto ovg ON ovg.id = og.opcao_voto_id
                  LEFT JOIN core.proposicao pr  ON pr.id = vt.proposicao_objeto_id
                  LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                 WHERE (CAST(:ano AS integer) IS NULL
                        OR (vt.data >= make_date(:ano, 1, 1) AND vt.data < make_date(:ano + 1, 1, 1)))
                   AND (NOT :divergencias OR (ovp.nome IN ('Sim', 'Não') AND ov.nome <> ovp.nome))
                """;
        String meus = "WITH meus AS MATERIALIZED (SELECT * FROM core.voto WHERE deputado_id = :dep) ";
        long total = jdbc.sql(meus + "SELECT count(*) " + deOnde).params(p).query(Long.class).single();
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<DeputadosConsulta.Voto> itens = jdbc.sql(meus + """
                        SELECT vt.id_camara, vt.data, o.sigla, vt.descricao, pr.id_camara,
                               tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa,
                               ov.nome, ovp.nome, ovg.nome, vt.aprovacao
                        """ + deOnde + " ORDER BY vt.data DESC, vt.data_hora_registro DESC NULLS LAST, vt.id DESC"
                        + " LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query((rs, i) -> new DeputadosConsulta.Voto(rs.getString(1), rs.getObject(2, LocalDate.class),
                        rs.getString(3), rs.getString(4), proposicaoRef(rs, 5, 6, 7), rs.getString(8),
                        rs.getString(9), rs.getString(10), (Boolean) rs.getObject(11)))
                .list();
        return new Pagina<>(itens, f.pagina(), f.tamanho(), total);
    }

    @Override
    public Pagina<DeputadosConsulta.Autoria> autorias(DeputadosConsulta.FiltroAutorias f) {
        Optional<Integer> interno = idInterno(f.deputadoId());
        if (interno.isEmpty()) return new Pagina<>(List.of(), f.pagina(), f.tamanho(), 0);
        Map<String, Object> p = new HashMap<>();
        p.put("dep", interno.get());
        p.put("tipo", vazioParaNull(f.tipo()));
        p.put("proponente", f.soProponente());
        // Autorias do deputado primeiro (MATERIALIZED), pelo mesmo motivo da lista de votos.
        String minhas = "WITH minhas AS MATERIALIZED (SELECT * FROM core.autoria WHERE deputado_id = :dep) ";
        String deOnde = """
                  FROM minhas a
                  JOIN core.proposicao pr     ON pr.id = a.proposicao_id
                  JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                  LEFT JOIN core.situacao_proposicao sp ON sp.id = pr.situacao_id
                 WHERE (CAST(:tipo AS text) IS NULL OR tp.sigla = upper(:tipo))
                   AND (CAST(:proponente AS boolean) IS NULL OR a.proponente = :proponente)
                """;
        long total = jdbc.sql(minhas + "SELECT count(*) " + deOnde).params(p).query(Long.class).single();
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<DeputadosConsulta.Autoria> itens = jdbc.sql(minhas + """
                        SELECT pr.id_camara, tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa,
                               pr.data_apresentacao, sp.nome, a.proponente, a.ordem
                        """ + deOnde + " ORDER BY pr.data_apresentacao DESC, pr.id DESC LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query((rs, i) -> new DeputadosConsulta.Autoria(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getObject(4, LocalDateTime.class), rs.getString(5), rs.getBoolean(6), rs.getInt(7)))
                .list();
        return new Pagina<>(itens, f.pagina(), f.tamanho(), total);
    }

    @Override
    public DeputadosConsulta.Atuacao atuacao(int id, int legislatura) {
        List<DeputadosConsulta.CargoOrgao> orgaos = jdbc.sql("""
                        SELECT o.id_camara, o.sigla, o.nome, m.titulo, m.inicio, m.fim
                          FROM core.membro_orgao m
                          JOIN core.orgao o       ON o.id = m.orgao_id
                          JOIN core.legislatura l ON l.id = :leg
                         WHERE m.deputado_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                           AND m.inicio <= l.data_fim AND COALESCE(m.fim, 'infinity'::date) >= l.data_inicio
                         ORDER BY m.fim IS NULL DESC, m.fim DESC, m.inicio DESC
                        """)
                .param("id", id).param("leg", legislatura)
                .query((rs, i) -> new DeputadosConsulta.CargoOrgao(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getObject(5, LocalDate.class), rs.getObject(6, LocalDate.class)))
                .list();
        List<DeputadosConsulta.FrenteMembro> frentes = jdbc.sql("""
                        SELECT f.id_camara, f.titulo, mf.titulo, f.legislatura_id
                          FROM core.membro_frente mf JOIN core.frente f ON f.id = mf.frente_id
                         WHERE mf.deputado_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                           AND f.legislatura_id = :leg
                         ORDER BY mf.titulo = 'Coordenador' DESC, f.titulo
                        """)
                .param("id", id).param("leg", legislatura)
                .query((rs, i) -> new DeputadosConsulta.FrenteMembro(rs.getInt(1), rs.getString(2),
                        rs.getString(3), rs.getInt(4)))
                .list();
        int relatorias = jdbc.sql("""
                        SELECT count(*) FROM core.proposicao
                         WHERE relator_atual_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                        """).param("id", id).query(Integer.class).single();
        return new DeputadosConsulta.Atuacao(orgaos, frentes, relatorias);
    }

    @Override
    public List<DeputadosConsulta.Mandato> trajetoria(int id) {
        return jdbc.sql("""
                        SELECT m.legislatura_id, p.sigla, p.id_camara, m.uf, m.situacao, m.condicao_eleitoral, m.inicio, m.fim
                          FROM core.deputado_mandato m LEFT JOIN core.partido p ON p.id = m.partido_id
                         WHERE m.deputado_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                         ORDER BY m.inicio, m.id
                        """)
                .param("id", id).query(ConsultaDeputadosAdapter::mandato).list();
    }

    private Optional<Integer> idInterno(int idCamara) {
        return jdbc.sql("SELECT id FROM core.deputado WHERE id_camara = :id").param("id", idCamara)
                .query(Integer.class).optional();
    }

    @Override
    public boolean existe(int id) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM core.deputado WHERE id_camara = :id)").param("id", id)
                .query(Boolean.class).single();
    }

    // ------------------------------------------------------------------------------------------------

    static Metricas metricas(ResultSet rs) throws SQLException {
        return new Metricas(rs.getLong("gasto"), rs.getInt("lanc"), rs.getInt("vex"), rs.getInt("vreg"),
                rs.getInt("op"), rs.getInt("fi"), rs.getInt("og"), rs.getInt("al"), rs.getInt("reu"),
                rs.getInt("preu"), rs.getInt("pa"), rs.getInt("pt"));
    }

    private static DeputadosConsulta.Mandato mandato(ResultSet rs, int i) throws SQLException {
        return new DeputadosConsulta.Mandato(rs.getInt(1), rs.getString(2), inteiroOuNull(rs, 3),
                rs.getString(4), rs.getString(5), rs.getString(6), rs.getObject(7, LocalDate.class),
                rs.getObject(8, LocalDate.class));
    }

    static Refs.ProposicaoRef proposicaoRef(ResultSet rs, int id, int titulo, int ementa) throws SQLException {
        Object valor = rs.getObject(id);
        return valor == null ? null : new Refs.ProposicaoRef(rs.getInt(id), rs.getString(titulo), rs.getString(ementa));
    }

    private static Double umaCasa(ResultSet rs, int coluna) throws SQLException {
        Object v = rs.getObject(coluna);
        return v == null ? null : Math.round(rs.getDouble(coluna) * 10) / 10.0;
    }

    private static List<String> lista(Array array) throws SQLException {
        return array == null ? List.of() : Arrays.asList((String[]) array.getArray());
    }

    /** getObject devolve Short para smallint: converte qualquer número (ou null) para Integer. */
    static Integer inteiroOuNull(ResultSet rs, int coluna) throws SQLException {
        Object v = rs.getObject(coluna);
        return v == null ? null : ((Number) v).intValue();
    }

    static String vazioParaNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
