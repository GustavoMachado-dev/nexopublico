package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndexQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.IndexQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Critério de cada tipo no sitemap:
 * <ul>
 *   <li>deputados: com resumo calculado (leitura.resumo_deputado), isto é, com mandato num ano carregado;</li>
 *   <li>proposições e votações: todas as da base;</li>
 *   <li>partidos: com mandato de algum deputado numa legislatura com resumo calculado;</li>
 *   <li>frentes: das legislaturas com resumo calculado;</li>
 *   <li>órgãos: com membros ou eventos na base;</li>
 *   <li>fornecedores: só pessoa jurídica (CNPJ, 14 dígitos), com despesa na base. Pessoa física fica de fora
 *       (decisão D-4 da especificação de circulação).</li>
 * </ul>
 * Data de atualização: a conclusão da carga em carga_id da entidade raiz. Suppliers não têm carga_id: vale a
 * carga de despesas mais recente em que aparecem (uma agregação sobre core.despesa, guardada em cache).
 */
@Component
public class IndexQueryAdapter implements IndexQueryPort {

    private static final String LEGISLATURAS_DA_BASE = "(SELECT DISTINCT legislatura_id FROM leitura.resumo_deputado)";
    private static final String CARGA = "(SELECT concluida_em FROM controle.carga c WHERE c.id = %s)";

    /**
     * @param antes  CTE opcional, antes do SELECT.
     * @param de     FROM e WHERE, com o alias x.
     * @param id     Expressão do id da URL.
     * @param carga  Expressão do carga_id.
     */
    private record Query(String antes, String de, String id, String carga) {}

    private static final Map<IndexKind, Query> CONSULTAS = Map.of(
            IndexKind.DEPUTADOS, new Query("",
                    "core.deputado x WHERE EXISTS (SELECT 1 FROM leitura.resumo_deputado r WHERE r.deputado_id = x.id)",
                    "x.id_camara", "x.carga_id"),
            IndexKind.PROPOSICOES, new Query("", "core.proposicao x", "x.id_camara", "x.carga_id"),
            IndexKind.VOTACOES, new Query("", "core.votacao x", "x.id_camara", "x.carga_id"),
            IndexKind.PARTIDOS, new Query("",
                    "core.partido x WHERE EXISTS (SELECT 1 FROM core.deputado_mandato m WHERE m.partido_id = x.id"
                            + " AND m.legislatura_id IN " + LEGISLATURAS_DA_BASE + ")",
                    "x.id_camara", "x.carga_id"),
            IndexKind.FRENTES, new Query("", "core.frente x WHERE x.legislatura_id IN " + LEGISLATURAS_DA_BASE,
                    "x.id_camara", "x.carga_id"),
            IndexKind.ORGAOS, new Query("",
                    "core.orgao x WHERE EXISTS (SELECT 1 FROM core.membro_orgao m WHERE m.orgao_id = x.id)"
                            + " OR EXISTS (SELECT 1 FROM core.evento_orgao e WHERE e.orgao_id = x.id)",
                    "x.id_camara", "x.carga_id"),
            IndexKind.FORNECEDORES, new Query(
                    "WITH ultima AS (SELECT fornecedor_id, max(carga_id) AS carga_id FROM core.despesa GROUP BY fornecedor_id) ",
                    "core.fornecedor x JOIN ultima u ON u.fornecedor_id = x.id WHERE length(x.cnpj_cpf) = 14",
                    "x.id", "u.carga_id"));

    private final JdbcClient jdbc;

    public IndexQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public IndexQueries.Kind tipo(IndexKind tipo) {
        Query c = CONSULTAS.get(tipo);
        return jdbc.sql(c.antes() + "SELECT count(*), max(" + CARGA.formatted(c.carga()) + ") FROM " + c.de())
                .query((rs, i) -> new IndexQueries.Kind(tipo.caminho(), rs.getLong(1), rs.getObject(2, OffsetDateTime.class)))
                .single();
    }

    @Override
    public List<IndexQueries.Item> itens(IndexKind tipo, int pagina, int itens) {
        Query c = CONSULTAS.get(tipo);
        return jdbc.sql(c.antes() + "SELECT " + c.id() + "::text, " + CARGA.formatted(c.carga()) + " FROM " + c.de()
                        + " ORDER BY " + c.id() + " LIMIT :itens OFFSET :deslocamento")
                .param("itens", itens).param("deslocamento", (long) (pagina - 1) * itens)
                .query((rs, i) -> new IndexQueries.Item(rs.getString(1), rs.getObject(2, OffsetDateTime.class)))
                .list();
    }
}
