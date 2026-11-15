package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.Refs;
import br.dev.gfmachado.nexopublico.core.port.consulta.LegislativeProposalQueryPort;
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
public class LegislativeProposalQueryAdapter implements LegislativeProposalQueryPort {

    private static final String TITULO = "tp.sigla || ' ' || pr.numero || '/' || pr.ano";

    private final JdbcClient jdbc;

    public LegislativeProposalQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<LegislativeProposalQueries.Listing> listar(LegislativeProposalQueries.Filter f) {
        Map<String, Object> p = new HashMap<>();
        String texto = vazioParaNull(f.texto());
        // Tipos e autor resolvidos para ids antes: com os valores conhecidos, o planejador usa os índices
        // (tipo, data) em vez de percorrer todas as proposições pela data.
        List<Integer> tipos = jdbc.sql(f.tipos() == null || f.tipos().isEmpty()
                        ? "SELECT id FROM core.tipo_proposicao WHERE pode_virar_norma"
                        : "SELECT id FROM core.tipo_proposicao WHERE sigla IN (:siglas)")
                .param("siglas", f.tipos() == null || f.tipos().isEmpty() ? List.of("")
                        : f.tipos().stream().map(String::toUpperCase).toList())
                .query(Integer.class).list();
        if (tipos.isEmpty()) return new Page<>(List.of(), f.pagina(), f.tamanho(), 0);
        Integer autor = f.autor() == null ? null
                : jdbc.sql("SELECT id FROM core.deputado WHERE id_camara = :id").param("id", f.autor())
                        .query(Integer.class).optional().orElse(-1);
        p.put("texto", texto);
        p.put("tipos", tipos);
        p.put("ano", f.ano());
        p.put("numero", f.numero());
        p.put("autor", autor);
        p.put("partido", vazioParaNull(f.partidoAutor()));
        p.put("tema", f.tema());
        p.put("situacao", f.situacao());
        p.put("orgao", f.orgao());
        p.put("parada", f.paradaHaDias());
        p.put("apIni", f.apresentacaoInicio());
        p.put("apFim", f.apresentacaoFim());

        String deOnde = """
                  FROM core.proposicao pr
                  JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                  LEFT JOIN core.situacao_proposicao sp ON sp.id = pr.situacao_id
                  LEFT JOIN core.orgao o ON o.id = pr.orgao_atual_id
                 WHERE (CAST(:texto AS text) IS NULL OR pr.busca @@ websearch_to_tsquery('core.portugues', :texto))
                   AND pr.tipo_proposicao_id IN (:tipos)
                   AND (CAST(:ano AS smallint) IS NULL OR pr.ano = :ano)
                   AND (CAST(:numero AS integer) IS NULL OR pr.numero = :numero)
                   AND (CAST(:autor AS integer) IS NULL OR pr.id IN (
                        SELECT a.proposicao_id FROM core.autoria a WHERE a.deputado_id = :autor))
                   AND (CAST(:partido AS text) IS NULL OR EXISTS (
                        SELECT 1 FROM core.autoria a
                          JOIN core.deputado_mandato m ON m.deputado_id = a.deputado_id
                               AND pr.data_apresentacao::date BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date)
                          JOIN core.partido pa ON pa.id = m.partido_id
                         WHERE a.proposicao_id = pr.id AND upper(pa.sigla) = upper(:partido)))
                   AND (CAST(:tema AS integer) IS NULL OR EXISTS (
                        SELECT 1 FROM core.proposicao_tema pt JOIN core.tema t ON t.id = pt.tema_id
                         WHERE pt.proposicao_id = pr.id AND t.cod_camara = :tema))
                   AND (CAST(:situacao AS integer) IS NULL OR sp.cod_camara = :situacao)
                   AND (CAST(:orgao AS integer) IS NULL OR o.id_camara = :orgao)
                   AND (CAST(:parada AS integer) IS NULL
                        OR pr.ultima_tramitacao_em < now() - make_interval(days => CAST(:parada AS integer)))
                   AND (CAST(:apIni AS date) IS NULL OR pr.data_apresentacao >= :apIni)
                   AND (CAST(:apFim AS date) IS NULL OR pr.data_apresentacao < CAST(:apFim AS date) + 1)
                """;
        long total = jdbc.sql("SELECT count(*) " + deOnde).params(p).query(Long.class).single();

        String ordem = switch (f.ordem()) {
            case RELEVANCIA -> texto != null
                    ? "ts_rank(pr.busca, websearch_to_tsquery('core.portugues', :texto)) DESC, pr.data_apresentacao DESC"
                    : "pr.data_apresentacao DESC";
            case APRESENTACAO -> "pr.data_apresentacao DESC";
            case ULTIMA_TRAMITACAO -> "pr.ultima_tramitacao_em DESC NULLS LAST";
        };
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<LegislativeProposalQueries.Listing> itens = jdbc.sql("SELECT pr.id_camara, " + TITULO + """
                        , tp.nome, pr.ementa, pr.data_apresentacao, sp.nome, o.sigla, pr.ultima_tramitacao_em,
                          (SELECT a.nome FROM core.autoria a WHERE a.proposicao_id = pr.id ORDER BY a.ordem LIMIT 1)
                        """ + deOnde + " ORDER BY " + ordem + ", pr.id DESC LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query((rs, i) -> new LegislativeProposalQueries.Listing(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getObject(5, LocalDateTime.class), rs.getString(6), rs.getString(7),
                        rs.getObject(8, LocalDateTime.class), rs.getString(9)))
                .list();
        return new Page<>(itens, f.pagina(), f.tamanho(), total);
    }

    @Override
    public Optional<LegislativeProposalQueries.Detail> detalhe(int id) {
        record Header(int interno, LegislativeProposalQueries.Detail parcial) {}

        Optional<Header> cab = jdbc.sql("SELECT pr.id, pr.id_camara, " + TITULO + """
                        , tp.sigla, tp.nome, pr.numero, pr.ano, pr.ementa, pr.keywords, pr.data_apresentacao, sp.nome,
                          o.id_camara, o.sigla, o.nome, r.id_camara, r.nome_parlamentar, pr.regime, pr.despacho_atual,
                          pr.ultima_tramitacao_em, pr.url_inteiro_teor,
                          pp.id_camara, tpp.sigla || ' ' || pp.numero || '/' || pp.ano, pp.ementa,
                          (SELECT count(*) FROM core.proposicao ap WHERE ap.proposicao_principal_id = pr.id)
                          FROM core.proposicao pr
                          JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                          LEFT JOIN core.situacao_proposicao sp ON sp.id = pr.situacao_id
                          LEFT JOIN core.orgao o     ON o.id = pr.orgao_atual_id
                          LEFT JOIN core.deputado r  ON r.id = pr.relator_atual_id
                          LEFT JOIN core.proposicao pp      ON pp.id = pr.proposicao_principal_id
                          LEFT JOIN core.tipo_proposicao tpp ON tpp.id = pp.tipo_proposicao_id
                         WHERE pr.id_camara = :id
                        """)
                .param("id", id)
                .query((rs, i) -> new Header(rs.getInt(1), new LegislativeProposalQueries.Detail(
                        rs.getInt(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getInt(6), rs.getInt(7),
                        rs.getString(8), rs.getString(9), rs.getObject(10, LocalDateTime.class), rs.getString(11),
                        rs.getObject(12) == null ? null : new Refs.LegislativeBodyRef(rs.getInt(12), rs.getString(13), rs.getString(14)),
                        rs.getObject(15) == null ? null : new Refs.DeputyRef(rs.getInt(15), rs.getString(16), null, null),
                        rs.getString(17), rs.getString(18), rs.getObject(19, LocalDateTime.class), rs.getString(20),
                        proposicaoRef(rs, 21, 22, 23), rs.getInt(24),
                        List.of(), List.of(), List.of(), List.of())))
                .optional();
        if (cab.isEmpty()) return Optional.empty();
        int interno = cab.get().interno();
        LegislativeProposalQueries.Detail d = cab.get().parcial();

        List<LegislativeProposalQueries.Author> autores = jdbc.sql("""
                        SELECT a.nome, d.id_camara, ta.nome, a.proponente
                          FROM core.autoria a
                          LEFT JOIN core.deputado d    ON d.id = a.deputado_id
                          LEFT JOIN core.tipo_autor ta ON ta.id = a.tipo_autor_id
                         WHERE a.proposicao_id = :p ORDER BY a.ordem
                        """)
                .param("p", interno)
                .query((rs, i) -> new LegislativeProposalQueries.Author(rs.getString(1), inteiroOuNull(rs, 2),
                        rs.getString(3), rs.getBoolean(4))).list();
        List<String> temas = jdbc.sql("""
                        SELECT t.nome FROM core.proposicao_tema pt JOIN core.tema t ON t.id = pt.tema_id
                         WHERE pt.proposicao_id = :p ORDER BY pt.relevancia DESC NULLS LAST, t.nome
                        """)
                .param("p", interno).query(String.class).list();
        List<LegislativeProposalQueries.ProcessingStep> tramitacoes = jdbc.sql("""
                        SELECT t.sequencia, t.data_hora, o.sigla, tt.nome, sp.nome, t.despacho
                          FROM core.tramitacao t
                          LEFT JOIN core.orgao o                ON o.id = t.orgao_id
                          LEFT JOIN core.tipo_tramitacao tt     ON tt.id = t.tipo_tramitacao_id
                          LEFT JOIN core.situacao_proposicao sp ON sp.id = t.situacao_id
                         WHERE t.proposicao_id = :p ORDER BY t.sequencia DESC
                        """)
                .param("p", interno)
                .query((rs, i) -> new LegislativeProposalQueries.ProcessingStep(rs.getInt(1),
                        rs.getObject(2, LocalDateTime.class), rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getString(6))).list();
        List<Refs.VotingEventRef> votacoes = jdbc.sql("""
                        SELECT DISTINCT vt.id_camara, vt.data, o.sigla, vt.descricao, vt.aprovacao, vt.data_hora_registro
                          FROM core.votacao vt JOIN core.orgao o ON o.id = vt.orgao_id
                         WHERE vt.proposicao_objeto_id = :p
                            OR vt.id IN (SELECT votacao_id FROM core.votacao_proposicao WHERE proposicao_id = :p)
                         ORDER BY vt.data DESC, vt.data_hora_registro DESC NULLS LAST
                        """)
                .param("p", interno)
                .query((rs, i) -> new Refs.VotingEventRef(rs.getString(1), rs.getObject(2, LocalDate.class),
                        rs.getString(3), rs.getString(4), (Boolean) rs.getObject(5))).list();

        return Optional.of(new LegislativeProposalQueries.Detail(d.id(), d.titulo(), d.siglaTipo(), d.tipo(), d.numero(),
                d.ano(), d.ementa(), d.keywords(), d.apresentacao(), d.situacao(), d.orgaoAtual(), d.relator(),
                d.regime(), d.despacho(), d.ultimaTramitacao(), d.urlInteiroTeor(), d.principal(), d.apensadas(),
                autores, temas, tramitacoes, votacoes));
    }
}
