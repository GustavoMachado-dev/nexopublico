package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaAnalisesPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;

import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.ConsultaDeputadosAdapter.CTE_ATUAL;

@Component
public class ConsultaAnalisesAdapter implements ConsultaAnalisesPorta {

    private static final int PLENARIO = 180;

    private final JdbcClient jdbc;

    public ConsultaAnalisesAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AnalisesConsulta.VotoBinario> votosPlenario(int legislatura) {
        return jdbc.sql("""
                        SELECT d.id_camara, v.votacao_id, ov.nome = 'Sim'
                          FROM core.voto v
                          JOIN core.votacao vt    ON vt.id = v.votacao_id AND vt.legislatura_id = v.legislatura_id
                          JOIN core.orgao o       ON o.id = vt.orgao_id AND o.id_camara = :plenario
                          JOIN core.opcao_voto ov ON ov.id = v.opcao_voto_id AND ov.nome IN ('Sim', 'Não')
                          JOIN core.deputado d    ON d.id = v.deputado_id
                         WHERE v.legislatura_id = :leg
                        """)
                .param("leg", legislatura).param("plenario", PLENARIO)
                .query((rs, i) -> new AnalisesConsulta.VotoBinario(rs.getInt(1), rs.getInt(2), rs.getBoolean(3)))
                .list();
    }

    @Override
    public List<AnalisesConsulta.DeputadoInfo> deputados(int legislatura) {
        // Inclui quem votou na legislatura sem mandato registrado nela (o histórico da Câmara não traz alguns
        // suplentes): o nome vem do cadastro, e partido e UF ficam nulos.
        return jdbc.sql("WITH " + CTE_ATUAL + """
                         SELECT d.id_camara, d.nome_parlamentar, p.sigla, a.uf
                           FROM core.deputado d
                           LEFT JOIN atual a        ON a.deputado_id = d.id
                           LEFT JOIN core.partido p ON p.id = a.partido_id
                          WHERE a.deputado_id IS NOT NULL
                             OR EXISTS (SELECT 1 FROM core.voto v WHERE v.deputado_id = d.id AND v.legislatura_id = :leg)
                        """)
                .param("leg", legislatura)
                .query((rs, i) -> new AnalisesConsulta.DeputadoInfo(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4))).list();
    }

    @Override
    public List<AnalisesConsulta.MembrosFrente> membrosFrentes(int legislatura) {
        return jdbc.sql("""
                        SELECT f.id_camara, f.titulo, array_agg(d.id_camara ORDER BY d.id_camara)
                          FROM core.frente f
                          JOIN core.membro_frente mf ON mf.frente_id = f.id
                          JOIN core.deputado d       ON d.id = mf.deputado_id
                         WHERE f.legislatura_id = :leg
                         GROUP BY f.id_camara, f.titulo
                        """)
                .param("leg", legislatura)
                .query((rs, i) -> {
                    Integer[] ids = (Integer[]) rs.getArray(3).getArray();
                    int[] membros = new int[ids.length];
                    for (int k = 0; k < ids.length; k++) membros[k] = ids[k];
                    return new AnalisesConsulta.MembrosFrente(rs.getInt(1), rs.getString(2), membros);
                }).list();
    }

    /**
     * Uma "passagem" é o período em que a proposição ficou num órgão: da primeira tramitação nele até a
     * primeira tramitação em outro órgão. Entram as passagens encerradas no ano.
     */
    @Override
    public List<AnalisesConsulta.Gargalo> gargalos(int ano, List<String> tipos, int minimoPassagens) {
        boolean semTipos = tipos == null || tipos.isEmpty();
        return jdbc.sql("""
                        WITH base AS (
                            SELECT tr.proposicao_id, tr.sequencia, tr.data_hora, tr.orgao_id,
                                   CASE WHEN tr.orgao_id IS DISTINCT FROM lag(tr.orgao_id) OVER w THEN 1 ELSE 0 END AS mudou
                              FROM core.tramitacao tr
                              JOIN core.proposicao p       ON p.id = tr.proposicao_id
                              JOIN core.tipo_proposicao tp ON tp.id = p.tipo_proposicao_id
                             WHERE (:semTipos OR tp.sigla IN (:tipos))
                            WINDOW w AS (PARTITION BY tr.proposicao_id ORDER BY tr.sequencia)
                        ), grupos AS (
                            SELECT *, sum(mudou) OVER (PARTITION BY proposicao_id ORDER BY sequencia) AS g FROM base
                        ), passagens AS (
                            SELECT proposicao_id, g, min(orgao_id) AS orgao_id, min(data_hora) AS inicio
                              FROM grupos GROUP BY proposicao_id, g
                        ), com_fim AS (
                            SELECT *, lead(inicio) OVER (PARTITION BY proposicao_id ORDER BY g) AS fim FROM passagens
                        )
                        SELECT o.id_camara, o.sigla, o.nome, count(*) AS passagens,
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY extract(epoch FROM c.fim - c.inicio) / 86400),
                               percentile_cont(0.9) WITHIN GROUP (ORDER BY extract(epoch FROM c.fim - c.inicio) / 86400),
                               (SELECT count(*) FROM core.proposicao pp WHERE pp.orgao_atual_id = o.id)
                          FROM com_fim c JOIN core.orgao o ON o.id = c.orgao_id
                         WHERE c.fim >= make_date(:ano, 1, 1) AND c.fim < make_date(:ano + 1, 1, 1)
                         GROUP BY o.id, o.id_camara, o.sigla, o.nome
                        HAVING count(*) >= :minimo
                         ORDER BY 5 DESC
                        """)
                .param("semTipos", semTipos)
                .param("tipos", semTipos ? List.of("") : tipos.stream().map(String::toUpperCase).toList())
                .param("ano", ano)
                .param("minimo", minimoPassagens)
                .query((rs, i) -> new AnalisesConsulta.Gargalo(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getInt(4), Math.round(rs.getDouble(5) * 10) / 10.0, Math.round(rs.getDouble(6) * 10) / 10.0,
                        rs.getInt(7))).list();
    }
}
