package br.dev.gfmachado.nexopublico.repository.adapter.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.model.query.Refs;
import br.dev.gfmachado.nexopublico.core.port.query.ParliamentaryFrontQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.query.DeputyQueryAdapter.emptyToNull;

/** Implements {@link br.dev.gfmachado.nexopublico.core.port.query.ParliamentaryFrontQueryPort} with projections. */
@Component
public class ParliamentaryFrontQueryAdapter implements ParliamentaryFrontQueryPort {

    private final JdbcClient jdbc;

    public ParliamentaryFrontQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<ParliamentaryFrontQueries.Listing> list(ParliamentaryFrontQueries.Filter f) {
        Map<String, Object> p = new HashMap<>();

        p.put("leg", f.term());
        p.put("busca", emptyToNull(f.search()));
        
        String fromWhere = """
                  FROM core.frente fr
                  LEFT JOIN core.deputado c ON c.id = fr.coordenador_id
                 WHERE fr.legislatura_id = :leg
                   AND (CAST(:busca AS text) IS NULL OR core.normalizar(fr.titulo) LIKE '%' || core.normalizar(:busca) || '%')
                """;
        
        long total = jdbc.sql("SELECT count(*) " + fromWhere)
                .params(p)
                .query(Long.class)
        .single();
        
        p.put("limite", f.size());
        p.put("deslocamento", f.offset());
        
        List<ParliamentaryFrontQueries.Listing> items = jdbc.sql("""
                        SELECT fr.id_camara, fr.titulo, fr.legislatura_id, c.nome_parlamentar,
                               (SELECT count(*) FROM core.membro_frente mf WHERE mf.frente_id = fr.id) AS membros
                        """ + fromWhere + " ORDER BY membros DESC, fr.titulo LIMIT :limite OFFSET :deslocamento")
                .params(p)
                .query(
                        (rs, i) -> new ParliamentaryFrontQueries.Listing(
                                rs.getInt(1), 
                                rs.getString(2), 
                                rs.getInt(3),
                                rs.getString(4), 
                                rs.getInt(5)
                        )
                )
        .list();
        
        return new Page<>(items, f.page(), f.size(), total);
    }

    @Override
    public Optional<ParliamentaryFrontQueries.Detail> detail(int id) {
       
        record Cab(
                int internal, 
                int term, 
                String title, 
                LocalDate creation, 
                String phone, 
                String situation,
                   String url, Refs.DeputyRef coordinator) {}

        Optional<Cab> hdr = jdbc.sql("""
                        SELECT fr.id, fr.legislatura_id, fr.titulo, fr.data_criacao, fr.telefone, fr.situacao,
                               fr.url_documento, c.id_camara, c.nome_parlamentar
                          FROM core.frente fr LEFT JOIN core.deputado c ON c.id = fr.coordenador_id
                         WHERE fr.id_camara = :id
                        """)
                        .param("id", id)
                        .query(
                                (rs, i) -> new Cab(
                                        rs.getInt(1), 
                                        rs.getInt(2), 
                                        rs.getString(3),
                                        rs.getObject(4, LocalDate.class), 
                                        rs.getString(5), 
                                        rs.getString(6), 
                                        rs.getString(7),
                                        rs.getObject(8) == null ? null 
                                                : new Refs.DeputyRef(
                                                        rs.getInt(8), 
                                                        rs.getString(9), 
                                                        null, 
                                                        null
                                                )
                                )
                        )
        .optional();
        
        if (hdr.isEmpty()) return Optional.empty();
        Cab c = hdr.get();

        List<ParliamentaryFrontQueries.Member> members = jdbc.sql("""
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
                .param("f", c.internal())
                .param("leg", c.term())
                .query(
                        (rs, i) -> new ParliamentaryFrontQueries.Member(
                                rs.getInt(1), 
                                rs.getString(2), 
                                rs.getString(3),
                                rs.getString(4), 
                                rs.getString(5)
                        )
                )
        .list();

        Map<String, Integer> counted = new java.util.TreeMap<>();
        
        members.forEach(m -> counted.merge(m.party() == null ? "Sem partido" : m.party(), 1, Integer::sum));
        
        List<ParliamentaryFrontQueries.PartyCount> byParty = counted.entrySet().stream()
                .map(e -> new ParliamentaryFrontQueries.PartyCount(e.getKey(), e.getValue()))
                .sorted(
                        (a, b) -> Integer.compare(
                                b.members(), 
                                a.members()
                                )
                        )
                .toList();

        return Optional.of(new ParliamentaryFrontQueries.Detail(
                id, 
                c.title(), 
                c.term(), 
                c.creation(), 
                c.phone(),
                c.situation(), 
                c.url(), 
                c.coordinator(), 
                members, 
                byParty
                )
        );
    }
}
