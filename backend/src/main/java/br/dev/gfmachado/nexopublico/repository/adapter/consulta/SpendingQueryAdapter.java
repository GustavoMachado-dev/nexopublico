package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.SpendingQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.DeputyQueryAdapter.vazioParaNull;

@Component
public class SpendingQueryAdapter implements SpendingQueryPort {

    private static final String FILTRO_MENSAL = """
             WHERE g.ano = :ano
               AND (CAST(:mes AS smallint) IS NULL OR g.mes = :mes)
               AND (CAST(:partido AS text) IS NULL
                    OR g.partido_id IN (SELECT id FROM core.partido WHERE upper(sigla) = upper(:partido)))
               AND (CAST(:uf AS text) IS NULL OR g.uf = upper(:uf))
               AND (CAST(:categoria AS smallint) IS NULL OR g.tipo_despesa_id = :categoria)
            """;

    private final JdbcClient jdbc;

    public SpendingQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SpendingQueries.Overview panorama(SpendingQueries.Filter f, int limiteRanking) {
        Map<String, Object> p = new HashMap<>();
        p.put("ano", f.ano());
        p.put("mes", f.mes());
        p.put("partido", vazioParaNull(f.partido()));
        p.put("uf", vazioParaNull(f.uf()));
        p.put("categoria", f.categoria());

        long[] totais = jdbc.sql("""
                        SELECT COALESCE(sum(total_liquido), 0), COALESCE(sum(lancamentos), 0), count(DISTINCT deputado_id)
                          FROM leitura.gasto_mensal g
                        """ + FILTRO_MENSAL)
                .params(p).query((rs, i) -> new long[]{rs.getLong(1), rs.getLong(2), rs.getLong(3)}).single();

        List<SpendingQueries.MonthValue> serie = jdbc.sql("""
                        SELECT g.mes, sum(g.total_liquido) FROM leitura.gasto_mensal g
                        """ + FILTRO_MENSAL + " GROUP BY g.mes ORDER BY g.mes")
                .params(p).query((rs, i) -> new SpendingQueries.MonthValue(rs.getInt(1), rs.getLong(2))).list();

        List<CategorySpending> categorias = jdbc.sql("""
                        SELECT g.tipo_despesa_id, t.nome, sum(g.total_liquido) AS total, sum(g.lancamentos)
                          FROM leitura.gasto_mensal g JOIN core.tipo_despesa t ON t.id = g.tipo_despesa_id
                        """ + FILTRO_MENSAL + " GROUP BY g.tipo_despesa_id, t.nome ORDER BY total DESC")
                .params(p).query((rs, i) -> new CategorySpending(rs.getInt(1), rs.getString(2), rs.getLong(3),
                        rs.getInt(4))).list();

        // Todos os deputados (distribuição na página); o ranking são os primeiros.
        List<SpendingQueries.DeputySpending> deputados = jdbc.sql("""
                        SELECT d.id_camara, d.nome_parlamentar,
                               (array_agg(pt.sigla ORDER BY g.mes DESC) FILTER (WHERE pt.sigla IS NOT NULL))[1],
                               (array_agg(g.uf ORDER BY g.mes DESC) FILTER (WHERE g.uf IS NOT NULL))[1],
                               sum(g.total_liquido) AS total, sum(g.lancamentos)
                          FROM leitura.gasto_mensal g
                          JOIN core.deputado d ON d.id = g.deputado_id
                          LEFT JOIN core.partido pt ON pt.id = g.partido_id
                        """ + FILTRO_MENSAL + """
                         GROUP BY d.id_camara, d.nome_parlamentar
                         ORDER BY total DESC, d.nome_parlamentar
                        """)
                .params(p).query((rs, i) -> new SpendingQueries.DeputySpending(rs.getInt(1), rs.getString(2),
                        rs.getString(3), rs.getString(4), rs.getLong(5), rs.getInt(6))).list();

        List<SpendingQueries.PartySpending> partidos = jdbc.sql("""
                        SELECT COALESCE(pt.sigla, 'Sem partido'), sum(g.total_liquido) AS total, count(DISTINCT g.deputado_id)
                          FROM leitura.gasto_mensal g LEFT JOIN core.partido pt ON pt.id = g.partido_id
                        """ + FILTRO_MENSAL + " GROUP BY 1 ORDER BY total DESC")
                .params(p).query((rs, i) -> new SpendingQueries.PartySpending(rs.getString(1), rs.getLong(2),
                        rs.getInt(3))).list();

        List<SpendingQueries.StateSpending> ufs = jdbc.sql("""
                        SELECT g.uf, sum(g.total_liquido) AS total, count(DISTINCT g.deputado_id)
                          FROM leitura.gasto_mensal g
                        """ + FILTRO_MENSAL + " AND g.uf IS NOT NULL GROUP BY g.uf ORDER BY g.uf")
                .params(p).query((rs, i) -> new SpendingQueries.StateSpending(rs.getString(1), rs.getLong(2), rs.getInt(3))).list();

        return new SpendingQueries.Overview(totais[0], totais[1], (int) totais[2], serie, categorias,
                deputados.subList(0, Math.min(limiteRanking, deputados.size())), partidos, deputados, ufs);
    }

    @Override
    public Page<SpendingQueries.Supplier> fornecedores(SpendingQueries.SupplierFilter f) {
        Map<String, Object> p = new HashMap<>();
        p.put("ano", f.ano());
        p.put("busca", vazioParaNull(f.busca()));
        p.put("digitos", f.busca() == null ? null : vazioParaNull(f.busca().replaceAll("\\D", "")));
        p.put("categoria", f.categoria());
        String agregado = """
                SELECT d.fornecedor_id, sum(d.valor_liquido) AS total, count(*) AS lancamentos,
                       count(DISTINCT d.deputado_id) AS deputados
                  FROM core.despesa d
                  JOIN core.fornecedor fo ON fo.id = d.fornecedor_id
                 WHERE d.ano = :ano
                   AND (CAST(:categoria AS smallint) IS NULL OR d.tipo_despesa_id = :categoria)
                   AND (CAST(:busca AS text) IS NULL
                        OR core.normalizar(fo.nome) LIKE '%' || core.normalizar(:busca) || '%'
                        OR (CAST(:digitos AS text) IS NOT NULL AND length(:digitos) >= 5 AND fo.cnpj_cpf LIKE :digitos || '%'))
                 GROUP BY d.fornecedor_id
                """;
        long total = jdbc.sql("SELECT count(*) FROM (" + agregado + ") x").params(p).query(Long.class).single();
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<SpendingQueries.Supplier> itens = jdbc.sql("SELECT fo.id, fo.nome, fo.cnpj_cpf, a.total, a.lancamentos, "
                        + "a.deputados FROM (" + agregado + ") a JOIN core.fornecedor fo ON fo.id = a.fornecedor_id "
                        + "ORDER BY a.total DESC, fo.id LIMIT :limite OFFSET :deslocamento")
                .params(p).query((rs, i) -> new SpendingQueries.Supplier(rs.getInt(1), rs.getString(2),
                        rs.getString(3), rs.getLong(4), rs.getInt(5), rs.getInt(6))).list();
        return new Page<>(itens, f.pagina(), f.tamanho(), total);
    }

    @Override
    public Page<SpendingQueries.UnusualEntry> lancamentosIncomuns(SpendingQueries.UnusualEntriesFilter f) {
        List<Integer> categorias = f.limites().keySet().stream()
                .filter(c -> f.categoria() == null || c.equals(f.categoria())).sorted().toList();
        if (categorias.isEmpty()) return new Page<>(List.of(), f.pagina(), f.tamanho(), 0);
        Map<String, Object> p = new HashMap<>();
        p.put("ano", f.ano());
        p.put("cats", arrayPg(categorias.stream().map(String::valueOf).toList()));
        p.put("lims", arrayPg(categorias.stream().map(c -> String.valueOf(f.limites().get(c)[0])).toList()));
        p.put("meds", arrayPg(categorias.stream().map(c -> String.valueOf(f.limites().get(c)[1])).toList()));
        // Limite e mediana de cada categoria entram como arrays: o lançamento é comparado com os da própria categoria.
        String acima = """
                  JOIN unnest(CAST(:cats AS smallint[]), CAST(:lims AS bigint[]), CAST(:meds AS bigint[]))
                       AS l(tipo, limite, mediana) ON l.tipo = d.tipo_despesa_id AND d.valor_liquido > l.limite
                """;
        long total = jdbc.sql("SELECT count(*) FROM core.despesa d" + acima + " WHERE d.ano = :ano")
                .params(p).query(Long.class).single();
        String ordem = switch (f.ordem() == null ? "" : f.ordem()) {
            case "valor" -> "d.valor_liquido DESC";
            case "data" -> "d.data_documento DESC NULLS LAST";
            default -> "d.valor_liquido::numeric / l.limite DESC";
        };
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<SpendingQueries.UnusualEntry> itens = jdbc.sql("""
                        SELECT dp.id_camara, dp.nome_parlamentar, pt.sigla, d.uf, t.id, t.nome, fo.id, fo.nome,
                               fo.cnpj_cpf, d.data_documento, d.num_documento, d.valor_liquido, l.limite, l.mediana,
                               d.url_documento
                          FROM core.despesa d
                        """ + acima + """
                          JOIN core.deputado dp        ON dp.id = d.deputado_id
                          JOIN core.tipo_despesa t     ON t.id = d.tipo_despesa_id
                          LEFT JOIN core.partido pt    ON pt.id = d.partido_id
                          LEFT JOIN core.fornecedor fo ON fo.id = d.fornecedor_id
                         WHERE d.ano = :ano
                        """ + " ORDER BY " + ordem + ", d.id LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query((rs, i) -> new SpendingQueries.UnusualEntry(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getInt(5), rs.getString(6), (Integer) rs.getObject(7, Integer.class),
                        rs.getString(8), rs.getString(9), rs.getObject(10, LocalDate.class), rs.getString(11),
                        rs.getLong(12), rs.getLong(13), rs.getLong(14), rs.getString(15)))
                .list();
        return new Page<>(itens, f.pagina(), f.tamanho(), total);
    }

    @Override
    public Map<Integer, String> categorias() {
        Map<Integer, String> nomes = new HashMap<>();
        jdbc.sql("SELECT id, nome FROM core.tipo_despesa").query(rs -> { nomes.put(rs.getInt(1), rs.getString(2)); });
        return nomes;
    }

    /** Literal de array do Postgres a partir de números já convertidos em texto (nada vem do usuário). */
    private static String arrayPg(List<String> numeros) {
        return "{" + String.join(",", numeros) + "}";
    }

    @Override
    public Optional<SpendingQueries.SupplierDetail> fornecedor(int id, int ano) {
        Optional<String[]> dados = jdbc.sql("SELECT nome, cnpj_cpf FROM core.fornecedor WHERE id = :id").param("id", id)
                .query((rs, i) -> new String[]{rs.getString(1), rs.getString(2)}).optional();
        if (dados.isEmpty()) return Optional.empty();

        long[] totais = jdbc.sql("""
                        SELECT COALESCE(sum(valor_liquido), 0), count(*) FROM core.despesa
                         WHERE ano = :ano AND fornecedor_id = :id
                        """)
                .param("ano", ano).param("id", id).query((rs, i) -> new long[]{rs.getLong(1), rs.getLong(2)}).single();
        List<SpendingQueries.DeputySpending> porDeputado = jdbc.sql("""
                        SELECT dp.id_camara, dp.nome_parlamentar,
                               (array_agg(pt.sigla ORDER BY d.mes DESC) FILTER (WHERE pt.sigla IS NOT NULL))[1],
                               (array_agg(d.uf ORDER BY d.mes DESC) FILTER (WHERE d.uf IS NOT NULL))[1],
                               sum(d.valor_liquido) AS total, count(*)
                          FROM core.despesa d
                          JOIN core.deputado dp ON dp.id = d.deputado_id
                          LEFT JOIN core.partido pt ON pt.id = d.partido_id
                         WHERE d.ano = :ano AND d.fornecedor_id = :id
                         GROUP BY dp.id_camara, dp.nome_parlamentar ORDER BY total DESC LIMIT 100
                        """)
                .param("ano", ano).param("id", id)
                .query((rs, i) -> new SpendingQueries.DeputySpending(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getLong(5), rs.getInt(6))).list();
        List<SpendingQueries.MonthValue> serie = jdbc.sql("""
                        SELECT mes, sum(valor_liquido) FROM core.despesa WHERE ano = :ano AND fornecedor_id = :id
                         GROUP BY mes ORDER BY mes
                        """)
                .param("ano", ano).param("id", id)
                .query((rs, i) -> new SpendingQueries.MonthValue(rs.getInt(1), rs.getLong(2))).list();
        List<CategorySpending> categorias = jdbc.sql("""
                        SELECT d.tipo_despesa_id, t.nome, sum(d.valor_liquido) AS total, count(*)
                          FROM core.despesa d JOIN core.tipo_despesa t ON t.id = d.tipo_despesa_id
                         WHERE d.ano = :ano AND d.fornecedor_id = :id
                         GROUP BY d.tipo_despesa_id, t.nome ORDER BY total DESC
                        """)
                .param("ano", ano).param("id", id)
                .query((rs, i) -> new CategorySpending(rs.getInt(1), rs.getString(2), rs.getLong(3), rs.getInt(4)))
                .list();
        return Optional.of(new SpendingQueries.SupplierDetail(id, dados.get()[0], dados.get()[1], ano, totais[0],
                (int) totais[1], porDeputado, serie, categorias));
    }
}
