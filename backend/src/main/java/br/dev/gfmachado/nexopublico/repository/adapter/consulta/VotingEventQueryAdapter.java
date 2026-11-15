package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.Refs;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotingEventQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.VotingEventQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.DeputyQueryAdapter.inteiroOuNull;
import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.DeputyQueryAdapter.proposicaoRef;
import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.DeputyQueryAdapter.vazioParaNull;

@Component
public class VotingEventQueryAdapter implements VotingEventQueryPort {

    /**
     * Result da votação em SQL, para o filtro: a mesma regra de {@link
     * br.dev.gfmachado.nexopublico.core.model.VotingOutcome#de} (aprovação informada; senão, a descrição).
     */
    static final String RESULTADO = """
            CASE WHEN vt.aprovacao THEN 'APROVADA' WHEN NOT vt.aprovacao THEN 'REJEITADA'
                 WHEN btrim(vt.descricao) ILIKE 'aprovad%' THEN 'APROVADA'
                 WHEN btrim(vt.descricao) ILIKE 'rejeitad%' THEN 'REJEITADA'
                 WHEN btrim(vt.descricao) ILIKE 'mantid%' THEN 'TEXTO_MANTIDO'
                 WHEN btrim(vt.descricao) ILIKE 'suprimid%' THEN 'TEXTO_SUPRIMIDO' END""";


    private final JdbcClient jdbc;

    public VotingEventQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<VotingEventQueries.Listing> listar(VotingEventQueries.Filter f) {
        Map<String, Object> p = new HashMap<>();
        p.put("inicio", f.inicio());
        p.put("fim", f.fim());
        p.put("orgao", vazioParaNull(f.orgao()));
        p.put("resultado", f.resultado() == null ? null : f.resultado().name());
        p.put("nominal", f.nominal());
        p.put("apertadas", f.apertadas());
        p.put("proposicao", f.proposicao());
        p.put("busca", vazioParaNull(f.busca()));
        String deOnde = """
                  FROM core.votacao vt
                  JOIN core.orgao o ON o.id = vt.orgao_id
                  LEFT JOIN core.proposicao pr      ON pr.id = vt.proposicao_objeto_id
                  LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                 WHERE vt.data BETWEEN :inicio AND :fim
                   AND (CAST(:orgao AS text) IS NULL OR upper(o.sigla) = upper(:orgao))
                   AND (CAST(:resultado AS text) IS NULL OR (""" + RESULTADO + """
                        ) = :resultado)
                   AND (CAST(:nominal AS boolean) IS NULL OR vt.nominal = :nominal)
                   AND (NOT :apertadas OR (vt.nominal AND vt.votos_sim + vt.votos_nao > 0
                        AND abs(vt.votos_sim - vt.votos_nao) <= 0.1 * (vt.votos_sim + vt.votos_nao)))
                   AND (CAST(:proposicao AS integer) IS NULL OR pr.id_camara = :proposicao
                        OR EXISTS (SELECT 1 FROM core.votacao_proposicao vp JOIN core.proposicao px ON px.id = vp.proposicao_id
                                    WHERE vp.votacao_id = vt.id AND px.id_camara = :proposicao))
                   AND (CAST(:busca AS text) IS NULL OR core.normalizar(vt.descricao) LIKE '%' || core.normalizar(:busca) || '%')
                """;
        long total = jdbc.sql("SELECT count(*) " + deOnde).params(p).query(Long.class).single();
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<VotingEventQueries.Listing> itens = jdbc.sql("""
                        SELECT vt.id_camara, vt.data, o.sigla, vt.descricao, pr.id_camara,
                               tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa,
                               vt.aprovacao, vt.votos_sim, vt.votos_nao, vt.votos_outros, vt.nominal
                        """ + deOnde + " ORDER BY vt.data DESC, vt.data_hora_registro DESC NULLS LAST, vt.id DESC "
                        + "LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query((rs, i) -> new VotingEventQueries.Listing(rs.getString(1), rs.getObject(2, LocalDate.class),
                        rs.getString(3), rs.getString(4), proposicaoRef(rs, 5, 6, 7), (Boolean) rs.getObject(8),
                        inteiroOuNull(rs, 9), inteiroOuNull(rs, 10), inteiroOuNull(rs, 11), rs.getBoolean(12)))
                .list();
        return new Page<>(itens, f.pagina(), f.tamanho(), total);
    }

    @Override
    public Optional<VotingEventQueries.Detail> detalhe(String id) {
        record Header(int interno, String id, LocalDate data, LocalDateTime registro, Refs.LegislativeBodyRef orgao,
                         Integer evento, String descricao, Boolean aprovada, Integer sim, Integer nao, Integer outros,
                         boolean nominal, Refs.LegislativeProposalRef objeto) {}

        Optional<Header> cab = jdbc.sql("""
                        SELECT vt.id, vt.id_camara, vt.data, vt.data_hora_registro, o.id_camara, o.sigla, o.nome,
                               e.id_camara, vt.descricao, vt.aprovacao, vt.votos_sim, vt.votos_nao, vt.votos_outros,
                               vt.nominal, pr.id_camara, tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa
                          FROM core.votacao vt
                          JOIN core.orgao o ON o.id = vt.orgao_id
                          LEFT JOIN core.evento e           ON e.id = vt.evento_id
                          LEFT JOIN core.proposicao pr      ON pr.id = vt.proposicao_objeto_id
                          LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE vt.id_camara = :id
                        """)
                .param("id", id)
                .query((rs, i) -> new Header(rs.getInt(1), rs.getString(2), rs.getObject(3, LocalDate.class),
                        rs.getObject(4, LocalDateTime.class),
                        new Refs.LegislativeBodyRef(rs.getInt(5), rs.getString(6), rs.getString(7)), inteiroOuNull(rs, 8),
                        rs.getString(9), (Boolean) rs.getObject(10), inteiroOuNull(rs, 11), inteiroOuNull(rs, 12),
                        inteiroOuNull(rs, 13), rs.getBoolean(14), proposicaoRef(rs, 15, 16, 17)))
                .optional();
        if (cab.isEmpty()) return Optional.empty();
        Header c = cab.get();

        List<Refs.LegislativeProposalRef> afetadas = jdbc.sql("""
                        SELECT pr.id_camara, tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa
                          FROM core.votacao_proposicao vp
                          JOIN core.proposicao pr      ON pr.id = vp.proposicao_id
                          JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE vp.votacao_id = :v AND vp.papel = 1
                         ORDER BY pr.data_apresentacao
                        """)
                .param("v", c.interno())
                .query((rs, i) -> new Refs.LegislativeProposalRef(rs.getInt(1), rs.getString(2), rs.getString(3))).list();

        List<VotingEventQueries.VotingGuidance> orientacoes = jdbc.sql("""
                        SELECT o.sigla, ov.nome FROM core.orientacao o JOIN core.opcao_voto ov ON ov.id = o.opcao_voto_id
                         WHERE o.votacao_id = :v ORDER BY o.tipo_lideranca DESC, o.sigla
                        """)
                .param("v", c.interno())
                .query((rs, i) -> new VotingEventQueries.VotingGuidance(rs.getString(1), rs.getString(2))).list();

        List<VotingEventQueries.PartyVoteTally> partidos = jdbc.sql("""
                        SELECT p.sigla, vp.sim, vp.nao, vp.abstencao, vp.obstrucao, ov.nome
                          FROM leitura.votacao_partido vp
                          JOIN core.partido p ON p.id = vp.partido_id
                          LEFT JOIN core.opcao_voto ov ON ov.id = vp.orientacao_id
                         WHERE vp.votacao_id = :v
                         ORDER BY vp.sim + vp.nao + vp.abstencao + vp.obstrucao DESC, p.sigla
                        """)
                .param("v", c.interno())
                .query((rs, i) -> new VotingEventQueries.PartyVoteTally(rs.getString(1), rs.getInt(2), rs.getInt(3),
                        rs.getInt(4), rs.getInt(5), rs.getString(6))).list();

        List<VotingEventQueries.IndividualVote> votos = jdbc.sql("""
                        SELECT d.id_camara, d.nome_parlamentar, p.sigla, m.uf, ov.nome
                          FROM core.voto v
                          JOIN core.votacao vt    ON vt.id = v.votacao_id AND vt.legislatura_id = v.legislatura_id
                          JOIN core.deputado d    ON d.id = v.deputado_id
                          JOIN core.opcao_voto ov ON ov.id = v.opcao_voto_id
                          LEFT JOIN core.partido p ON p.id = v.partido_id
                          LEFT JOIN LATERAL (
                              SELECT m.uf FROM core.deputado_mandato m
                               WHERE m.deputado_id = v.deputado_id AND vt.data BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date)
                               ORDER BY m.inicio DESC LIMIT 1) m ON true
                         WHERE v.votacao_id = :v
                         ORDER BY p.sigla, d.nome_parlamentar
                        """)
                .param("v", c.interno())
                .query((rs, i) -> new VotingEventQueries.IndividualVote(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5))).list();

        return Optional.of(new VotingEventQueries.Detail(c.id(), c.data(), c.registro(), c.orgao(), c.evento(),
                c.descricao(), c.aprovada(), c.sim(), c.nao(), c.outros(), c.nominal(), c.objeto(), afetadas,
                orientacoes, partidos, votos));
    }
}
