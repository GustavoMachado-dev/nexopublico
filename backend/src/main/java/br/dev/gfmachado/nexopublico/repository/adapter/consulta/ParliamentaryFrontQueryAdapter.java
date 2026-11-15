package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.Refs;
import br.dev.gfmachado.nexopublico.core.port.consulta.ParliamentaryFrontQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.DeputyQueryAdapter.vazioParaNull;

@Component
public class ParliamentaryFrontQueryAdapter implements ParliamentaryFrontQueryPort {

    private final JdbcClient jdbc;

    public ParliamentaryFrontQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<ParliamentaryFrontQueries.Listing> listar(ParliamentaryFrontQueries.Filter f) {
        Map<String, Object> p = new HashMap<>();
        p.put("leg", f.legislatura());
        p.put("busca", vazioParaNull(f.busca()));
        String deOnde = """
                  FROM core.frente fr
                  LEFT JOIN core.deputado c ON c.id = fr.coordenador_id
                 WHERE fr.legislatura_id = :leg
                   AND (CAST(:busca AS text) IS NULL OR core.normalizar(fr.titulo) LIKE '%' || core.normalizar(:busca) || '%')
                """;
        long total = jdbc.sql("SELECT count(*) " + deOnde).params(p).query(Long.class).single();
        p.put("limite", f.tamanho());
        p.put("deslocamento", f.deslocamento());
        List<ParliamentaryFrontQueries.Listing> itens = jdbc.sql("""
                        SELECT fr.id_camara, fr.titulo, fr.legislatura_id, c.nome_parlamentar,
                               (SELECT count(*) FROM core.membro_frente mf WHERE mf.frente_id = fr.id) AS membros
                        """ + deOnde + " ORDER BY membros DESC, fr.titulo LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query((rs, i) -> new ParliamentaryFrontQueries.Listing(rs.getInt(1), rs.getString(2), rs.getInt(3),
                        rs.getString(4), rs.getInt(5))).list();
        return new Page<>(itens, f.pagina(), f.tamanho(), total);
    }

    @Override
    public Optional<ParliamentaryFrontQueries.Detail> detalhe(int id) {
        record Cab(int interno, int legislatura, String titulo, LocalDate criacao, String telefone, String situacao,
                   String url, Refs.DeputyRef coordenador) {}
        Optional<Cab> cab = jdbc.sql("""
                        SELECT fr.id, fr.legislatura_id, fr.titulo, fr.data_criacao, fr.telefone, fr.situacao,
                               fr.url_documento, c.id_camara, c.nome_parlamentar
                          FROM core.frente fr LEFT JOIN core.deputado c ON c.id = fr.coordenador_id
                         WHERE fr.id_camara = :id
                        """)
                .param("id", id)
                .query((rs, i) -> new Cab(rs.getInt(1), rs.getInt(2), rs.getString(3),
                        rs.getObject(4, LocalDate.class), rs.getString(5), rs.getString(6), rs.getString(7),
                        rs.getObject(8) == null ? null : new Refs.DeputyRef(rs.getInt(8), rs.getString(9), null, null)))
                .optional();
        if (cab.isEmpty()) return Optional.empty();
        Cab c = cab.get();

        List<ParliamentaryFrontQueries.Member> membros = jdbc.sql("""
                        SELECT d.id_camara, d.nome_parlamentar, p.sigla, mm.uf, mf.titulo
                          FROM core.membro_frente mf
                          JOIN core.deputado d ON d.id = mf.deputado_id
                          LEFT JOIN LATERAL (
                              SELECT x.partido_id, x.uf FROM core.deputado_mandato x
                               WHERE x.deputado_id = mf.deputado_id AND x.legislatura_id = :leg
                               ORDER BY x.inicio DESC, x.id DESC LIMIT 1) mm ON true
                          LEFT JOIN core.partido p ON p.id = mm.partido_id
                         WHERE mf.frente_id = :f
                         ORDER BY mf.titulo = 'Coordenador' DESC, d.nome_parlamentar
                        """)
                .param("f", c.interno()).param("leg", c.legislatura())
                .query((rs, i) -> new ParliamentaryFrontQueries.Member(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5))).list();

        Map<String, Integer> contagem = new java.util.TreeMap<>();
        membros.forEach(m -> contagem.merge(m.partido() == null ? "Sem partido" : m.partido(), 1, Integer::sum));
        List<ParliamentaryFrontQueries.PartyCount> porPartido = contagem.entrySet().stream()
                .map(e -> new ParliamentaryFrontQueries.PartyCount(e.getKey(), e.getValue()))
                .sorted((a, b) -> Integer.compare(b.membros(), a.membros()))
                .toList();

        return Optional.of(new ParliamentaryFrontQueries.Detail(id, c.titulo(), c.legislatura(), c.criacao(), c.telefone(),
                c.situacao(), c.url(), c.coordenador(), membros, porPartido));
    }
}
