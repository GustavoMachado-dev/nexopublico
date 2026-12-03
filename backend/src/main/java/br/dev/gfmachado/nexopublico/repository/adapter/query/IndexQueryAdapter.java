package br.dev.gfmachado.nexopublico.repository.adapter.query;

import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;
import br.dev.gfmachado.nexopublico.core.port.query.IndexQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Criterion for each kind in the sitemap:
 * <ul>
 *     <li>deputies: with a computed summary ({@code leitura.resumo_deputado}), i.e. with a mandate in a loaded year;</li>
 *     <li>proposals and voting events: all of them in the database;</li>
 *     <li>parties: with some deputy's mandate in a term with a computed summary;</li>
 *     <li>parliamentary fronts: from the terms with a computed summary;</li>
 *     <li>legislative bodies: with members or events in the database;</li>
 *     <li>suppliers: legal entities only (CNPJ, 14 digits), with spending in the database. Individuals are left out
 *         (decision D-4 of the circulation specification).</li>
 * </ul>
 *
 * Last-modified date: the completion of the data load in the root entity's {@code carga_id}.
 * Suppliers have no {@code carga_id}: the latest expenses load in which they appear applies
 * (an aggregation over {@code core.despesa}, kept in cache).
 */
@Component
public class IndexQueryAdapter implements IndexQueryPort {

    private static final String DATABASE_TERMS = "(SELECT DISTINCT legislatura_id FROM leitura.resumo_deputado)";
    private static final String LOAD = "(SELECT concluida_em FROM controle.carga c WHERE c.id = %s)";

    /**
     * @param before Optional CTE, before the SELECT.
     * @param from   FROM and WHERE, with the alias x.
     * @param id     Expression of the id in the URL.
     * @param load   Expression of the {@code carga_id}.
     */
    private record Query(String before, String from, String id, String load) {}

    private static final Map<IndexKind, Query> QUERIES = Map.of(
            IndexKind.DEPUTIES, new Query(
                    "",
                    "core.deputado x WHERE EXISTS (SELECT 1 FROM leitura.resumo_deputado r WHERE r.deputado_id = x.id)",
                    "x.id_camara",
                    "x.carga_id"
            ),

            IndexKind.PROPOSALS, new Query("", "core.proposicao x", "x.id_camara", "x.carga_id"),

            IndexKind.VOTING_EVENTS, new Query("", "core.votacao x", "x.id_camara", "x.carga_id"),

            IndexKind.PARTIES, new Query(
                    "",
                    "core.partido x WHERE EXISTS (SELECT 1 FROM core.deputado_mandato m WHERE m.partido_id = x.id"
                            + " AND m.legislatura_id IN " + DATABASE_TERMS + ")",
                    "x.id_camara",
                    "x.carga_id"
            ),

            IndexKind.FRONTS, new Query(
                    "",
                    "core.frente x WHERE x.legislatura_id IN " + DATABASE_TERMS,
                    "x.id_camara",
                    "x.carga_id"
            ),

            IndexKind.BODIES, new Query(
                    "",
                    "core.orgao x WHERE EXISTS (SELECT 1 FROM core.membro_orgao m WHERE m.orgao_id = x.id)"
                            + " OR EXISTS (SELECT 1 FROM core.evento_orgao e WHERE e.orgao_id = x.id)",
                    "x.id_camara",
                    "x.carga_id"
            ),

            IndexKind.SUPPLIERS, new Query(
                    "WITH ultima AS (SELECT fornecedor_id, max(carga_id) AS carga_id FROM core.despesa GROUP BY fornecedor_id) ",
                    "core.fornecedor x JOIN ultima u ON u.fornecedor_id = x.id WHERE length(x.cnpj_cpf) = 14",
                    "x.id",
                    "u.carga_id"
            )
    );

    private final JdbcClient jdbc;

    public IndexQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public IndexQueries.Kind kind(IndexKind kind) {
        Query c = QUERIES.get(kind);

        return jdbc.sql(c.before() + "SELECT count(*), max(" + LOAD.formatted(c.load()) + ") FROM " + c.from())
                .query(
                        (rs, i) -> new IndexQueries.Kind(
                                kind.path(),
                                rs.getLong(1),
                                rs.getObject(2, OffsetDateTime.class)
                        )
                )
        .single();
    }

    @Override
    public List<IndexQueries.Item> items(IndexKind kind, int page, int items) {
        Query c = QUERIES.get(kind);

        return jdbc.sql(c.before() + "SELECT " + c.id() + "::text, " + LOAD.formatted(c.load()) + " FROM " + c.from() + " ORDER BY " + c.id() + " LIMIT :itens OFFSET :deslocamento")
                .param("itens", items)
                .param("deslocamento", (long) (page - 1) * items)
                .query(
                        (rs, i) -> new IndexQueries.Item(
                                rs.getString(1),
                                rs.getObject(2, OffsetDateTime.class)
                        )
                )
        .list();
    }
}
