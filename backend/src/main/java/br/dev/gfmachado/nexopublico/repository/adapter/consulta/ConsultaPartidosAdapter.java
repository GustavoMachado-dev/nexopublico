package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.PartidosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaPartidosPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.ConsultaDeputadosAdapter.CTE_ATUAL;
import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.ConsultaDeputadosAdapter.inteiroOuNull;

@Component
public class ConsultaPartidosAdapter implements ConsultaPartidosPorta {

    /** Plenário: coesão e alinhamento só fazem sentido onde há orientação de bancada. */
    private static final int PLENARIO = 180;

    private static final String CONSULTA = "WITH " + CTE_ATUAL + """
            , bancada AS (
                -- 'Fim de Mandato' é o estado terminal de quem concluiu o mandato: numa legislatura encerrada,
                -- é a situação do registro mais recente de cada deputado (não há mais 'Exercício'). Contá-lo
                -- mantém a bancada das legislaturas atuais (que não têm 'Fim de Mandato') e preenche as passadas.
                SELECT partido_id, count(*) FILTER (WHERE situacao IN ('Exercício', 'Fim de Mandato')) AS n
                  FROM atual GROUP BY partido_id
            ), coesao AS (
                SELECT vp.partido_id, avg(abs(vp.sim - vp.nao)::float8 / (vp.sim + vp.nao)) AS rice
                  FROM leitura.votacao_partido vp
                  JOIN core.votacao vt ON vt.id = vp.votacao_id AND vt.legislatura_id = :leg
                  JOIN core.orgao o    ON o.id = vt.orgao_id AND o.id_camara = :plenario
                 WHERE vp.sim + vp.nao >= 3
                 GROUP BY vp.partido_id
            ), governo AS (
                SELECT vp.partido_id, count(*) AS comparadas,
                       count(*) FILTER (WHERE vp.orientacao_id = og.opcao_voto_id) AS alinhadas
                  FROM leitura.votacao_partido vp
                  JOIN core.votacao vt     ON vt.id = vp.votacao_id AND vt.legislatura_id = :leg
                  JOIN core.orientacao og  ON og.votacao_id = vt.id AND og.sigla = 'Governo'
                  JOIN core.opcao_voto ovg ON ovg.id = og.opcao_voto_id AND ovg.nome IN ('Sim', 'Não')
                  JOIN core.opcao_voto ovp ON ovp.id = vp.orientacao_id AND ovp.nome IN ('Sim', 'Não')
                 GROUP BY vp.partido_id
            ), gasto AS (
                SELECT g.partido_id, sum(g.total_liquido) AS total, count(DISTINCT g.deputado_id) AS deputados
                  FROM leitura.gasto_mensal g JOIN core.legislatura l ON l.id = :leg
                 WHERE make_date(g.ano, g.mes, 1) BETWEEN l.data_inicio AND l.data_fim
                 GROUP BY g.partido_id
            )
            SELECT p.id_camara, p.sigla, p.nome, COALESCE(b.n, 0), c.rice, COALESCE(gv.comparadas, 0),
                   COALESCE(gv.alinhadas, 0), COALESCE(ga.total, 0), COALESCE(ga.deputados, 0)
              FROM core.partido p
              LEFT JOIN bancada b  ON b.partido_id = p.id
              LEFT JOIN coesao c   ON c.partido_id = p.id
              LEFT JOIN governo gv ON gv.partido_id = p.id
              LEFT JOIN gasto ga   ON ga.partido_id = p.id
            """;

    private final JdbcClient jdbc;

    public ConsultaPartidosAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PartidosConsulta.Listagem> listar(int legislatura) {
        return jdbc.sql(CONSULTA + " WHERE b.n > 0 OR c.rice IS NOT NULL ORDER BY COALESCE(b.n, 0) DESC, p.sigla")
                .param("leg", legislatura).param("plenario", PLENARIO)
                .query(ConsultaPartidosAdapter::listagem).list();
    }

    @Override
    public Optional<PartidosConsulta.Detalhe> detalhe(int id, int legislatura) {
        Optional<PartidosConsulta.Listagem> resumo = jdbc.sql(CONSULTA + " WHERE p.id_camara = :id")
                .param("leg", legislatura).param("plenario", PLENARIO).param("id", id)
                .query(ConsultaPartidosAdapter::listagem).optional();
        if (resumo.isEmpty()) return Optional.empty();

        Object[] extras = jdbc.sql("SELECT numero_eleitoral, url_logo FROM core.partido WHERE id_camara = :id")
                .param("id", id).query((rs, i) -> new Object[]{inteiroOuNull(rs, 1), rs.getString(2)}).single();

        List<PartidosConsulta.Membro> membros = jdbc.sql("WITH " + CTE_ATUAL + """
                         SELECT d.id_camara, d.nome_parlamentar, a.uf, a.situacao
                           FROM atual a
                           JOIN core.deputado d ON d.id = a.deputado_id
                           JOIN core.partido p  ON p.id = a.partido_id
                          WHERE p.id_camara = :id
                          ORDER BY a.situacao = 'Exercício' DESC, d.nome_parlamentar
                        """)
                .param("leg", legislatura).param("id", id)
                .query((rs, i) -> new PartidosConsulta.Membro(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4))).list();

        String migracoes = """
                WITH seq AS (
                    SELECT m.deputado_id, m.inicio, m.partido_id,
                           lag(m.partido_id) OVER (PARTITION BY m.deputado_id ORDER BY m.inicio, m.id) AS anterior
                      FROM core.deputado_mandato m WHERE m.legislatura_id = :leg
                ), alvo AS (SELECT id FROM core.partido WHERE id_camara = :id)
                SELECT d.id_camara, d.nome_parlamentar, outro.sigla, s.inicio
                  FROM seq s
                  JOIN core.deputado d ON d.id = s.deputado_id
                  LEFT JOIN core.partido outro ON outro.id = %s
                 WHERE s.anterior IS NOT NULL AND s.partido_id IS NOT NULL AND s.anterior <> s.partido_id
                   AND %s = (SELECT id FROM alvo)
                 ORDER BY s.inicio DESC
                """;
        List<PartidosConsulta.Migracao> entradas = jdbc.sql(migracoes.formatted("s.anterior", "s.partido_id"))
                .param("leg", legislatura).param("id", id).query(ConsultaPartidosAdapter::migracao).list();
        List<PartidosConsulta.Migracao> saidas = jdbc.sql(migracoes.formatted("s.partido_id", "s.anterior"))
                .param("leg", legislatura).param("id", id).query(ConsultaPartidosAdapter::migracao).list();

        List<PartidosConsulta.BancadaMes> bancada = jdbc.sql("""
                        SELECT mes::date, (
                                 SELECT count(DISTINCT m.deputado_id) FROM core.deputado_mandato m
                                  WHERE m.partido_id = (SELECT id FROM core.partido WHERE id_camara = :id)
                                    AND m.situacao = 'Exercício'
                                    AND mes::date BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date))
                          FROM core.legislatura l,
                               generate_series(date_trunc('month', l.data_inicio) + interval '1 month',
                                               LEAST(l.data_fim, current_date), interval '1 month') AS mes
                         WHERE l.id = :leg
                         ORDER BY mes
                        """)
                .param("leg", legislatura).param("id", id)
                .query((rs, i) -> new PartidosConsulta.BancadaMes(rs.getObject(1, LocalDate.class), rs.getInt(2)))
                .list();

        return Optional.of(new PartidosConsulta.Detalhe(resumo.get(), (Integer) extras[0], (String) extras[1],
                legislatura, membros, entradas, saidas, bancada));
    }

    private static PartidosConsulta.Listagem listagem(ResultSet rs, int i) throws SQLException {
        Object rice = rs.getObject(5);
        return new PartidosConsulta.Listagem(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                rice == null ? null : Math.round(rs.getDouble(5) * 1000) / 1000.0, rs.getInt(6), rs.getInt(7),
                rs.getLong(8), rs.getInt(9));
    }

    private static PartidosConsulta.Migracao migracao(ResultSet rs, int i) throws SQLException {
        return new PartidosConsulta.Migracao(rs.getInt(1), rs.getString(2), rs.getString(3),
                rs.getObject(4, LocalDate.class));
    }
}
