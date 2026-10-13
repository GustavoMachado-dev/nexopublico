package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;
import br.dev.gfmachado.nexopublico.core.port.ResumoGastosPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ResumoGastosAdapter implements ResumoGastosPorta {

    private final JdbcClient jdbc;

    public ResumoGastosAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<Integer, EstatisticaCategoria> estatisticas(int ano) {
        return jdbc.sql("""
                        SELECT tipo_despesa_id, lancamentos, mediana, mad, p90
                          FROM leitura.estatistica_categoria WHERE ano = :ano
                        """)
                .param("ano", ano)
                .query((rs, i) -> new EstatisticaCategoria(
                        rs.getInt(1), rs.getInt(2), rs.getLong(3), rs.getLong(4), rs.getLong(5)))
                .stream()
                .collect(Collectors.toMap(EstatisticaCategoria::tipoDespesaId, Function.identity()));
    }

    @Override
    public OptionalLong medianaGastoAnual(int ano) {
        Double mediana = jdbc.sql("""
                        SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY gasto_liquido)
                          FROM leitura.resumo_deputado WHERE ano = :ano AND lancamentos > 0
                        """)
                .param("ano", ano)
                .query((rs, i) -> rs.getObject(1) == null ? null : rs.getDouble(1)).list().getFirst();
        return mediana == null ? OptionalLong.empty() : OptionalLong.of(Math.round(mediana));
    }

    @Override
    @Transactional
    public void recalcularAno(int ano, Collection<EstatisticaCategoria> estatisticas) {
        Integer legislatura = jdbc.sql("""
                        SELECT id FROM core.legislatura
                         WHERE make_date(:ano, 7, 1) BETWEEN data_inicio AND data_fim
                        """)
                .param("ano", ano)
                .query(Integer.class).optional()
                .orElseThrow(() -> new IllegalStateException(
                        "Legislatura de " + ano + " não cadastrada: rode a carga de cadastros básicos antes"));

        jdbc.sql("DELETE FROM leitura.estatistica_categoria WHERE ano = :ano").param("ano", ano).update();
        for (EstatisticaCategoria e : estatisticas) {
            jdbc.sql("""
                    INSERT INTO leitura.estatistica_categoria (ano, tipo_despesa_id, lancamentos, mediana, mad, p90)
                    VALUES (:ano, :tipo, :lancamentos, :mediana, :mad, :p90)
                    """)
                    .param("ano", ano)
                    .param("tipo", e.tipoDespesaId())
                    .param("lancamentos", e.lancamentos())
                    .param("mediana", e.mediana())
                    .param("mad", e.mad())
                    .param("p90", e.p90())
                    .update();
        }

        // Partido e UF do mês: o mais frequente (o deputado pode ter trocado de partido no mês).
        jdbc.sql("DELETE FROM leitura.gasto_mensal WHERE ano = :ano").param("ano", ano).update();
        jdbc.sql("""
                INSERT INTO leitura.gasto_mensal (ano, mes, deputado_id, tipo_despesa_id, partido_id, uf,
                                                  total_liquido, lancamentos)
                SELECT ano, mes, deputado_id, tipo_despesa_id,
                       mode() WITHIN GROUP (ORDER BY partido_id),
                       mode() WITHIN GROUP (ORDER BY uf),
                       sum(valor_liquido), count(*)
                  FROM core.despesa WHERE ano = :ano
                 GROUP BY ano, mes, deputado_id, tipo_despesa_id
                """).param("ano", ano).update();

        // Zera o ano e regrava: deputado que deixou de ter lançamentos também fica correto.
        jdbc.sql("""
                UPDATE leitura.resumo_deputado SET gasto_liquido = 0, lancamentos = 0, calculado_em = now()
                 WHERE ano = :ano
                """).param("ano", ano).update();
        jdbc.sql("""
                INSERT INTO leitura.resumo_deputado (deputado_id, ano, legislatura_id, gasto_liquido, lancamentos)
                SELECT deputado_id, ano, :legislatura, sum(valor_liquido), count(*)
                  FROM core.despesa WHERE ano = :ano
                 GROUP BY deputado_id, ano
                ON CONFLICT (deputado_id, ano) DO UPDATE
                   SET gasto_liquido = EXCLUDED.gasto_liquido,
                       lancamentos   = EXCLUDED.lancamentos,
                       calculado_em  = now()
                """)
                .param("ano", ano)
                .param("legislatura", legislatura)
                .update();
    }
}
