package br.dev.gfmachado.nexopublico.repository.adapter.consulta;

import br.dev.gfmachado.nexopublico.core.model.Legislatura;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.Refs;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaReferenciasPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.ConsultaDeputadosAdapter.CTE_ATUAL;
import static br.dev.gfmachado.nexopublico.repository.adapter.consulta.ConsultaDeputadosAdapter.inteiroOuNull;

@Component
public class ConsultaReferenciasAdapter implements ConsultaReferenciasPorta {

    /** "PL 1234/2024", "pec 45", "PLP1/2023": busca direta pela identificação da proposição. */
    private static final Pattern IDENTIFICACAO = Pattern.compile("^\\s*([A-Za-z]{2,6})\\s*(\\d+)\\s*(?:/\\s*(\\d{2,4}))?\\s*$");

    private final JdbcClient jdbc;

    public ConsultaReferenciasAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ReferenciasConsulta.Referencias referencias(int legislatura) {
        List<Legislatura> legislaturas = jdbc.sql("SELECT id, data_inicio, data_fim FROM core.legislatura ORDER BY id DESC")
                .query((rs, i) -> new Legislatura(rs.getInt(1), rs.getObject(2, LocalDate.class),
                        rs.getObject(3, LocalDate.class))).list();
        List<Refs.Item> ufs = itens("SELECT sigla, sigla, nome FROM core.uf ORDER BY sigla");
        List<Refs.Item> partidos = jdbc.sql("WITH " + CTE_ATUAL + """
                         SELECT DISTINCT p.id_camara::text, p.sigla, p.nome
                           FROM atual a JOIN core.partido p ON p.id = a.partido_id ORDER BY p.sigla
                        """).param("leg", legislatura).query(ConsultaReferenciasAdapter::item).list();
        List<Refs.Item> temas = itens("SELECT cod_camara::text, NULL, nome FROM core.tema ORDER BY nome");
        List<Refs.Item> categorias = itens("SELECT id::text, NULL, nome FROM core.tipo_despesa ORDER BY nome");
        List<Refs.Item> tipos = itens("""
                SELECT DISTINCT ON (tp.sigla) tp.sigla, tp.sigla, tp.nome FROM core.tipo_proposicao tp
                 WHERE EXISTS (SELECT 1 FROM core.proposicao p WHERE p.tipo_proposicao_id = tp.id)
                 ORDER BY tp.sigla, tp.pode_virar_norma DESC, tp.cod_camara
                """);
        List<Refs.Item> situacoes = itens("""
                SELECT cod_camara::text, NULL, nome FROM core.situacao_proposicao
                 WHERE nome NOT LIKE 'Situação %' ORDER BY nome
                """);
        List<Refs.Item> tiposEvento = itens("SELECT id::text, NULL, nome FROM core.tipo_evento ORDER BY nome");
        List<Refs.Item> orgaos = itens("""
                SELECT o.id_camara::text, o.sigla, o.nome FROM core.orgao o
                  JOIN core.tipo_orgao t ON t.id = o.tipo_orgao_id AND t.nome ILIKE 'Comissão Permanente%'
                 WHERE o.data_fim IS NULL
                   AND EXISTS (SELECT 1 FROM core.membro_orgao m WHERE m.orgao_id = o.id
                                AND COALESCE(m.fim, 'infinity'::date) >= current_date)
                 ORDER BY o.sigla
                """);
        return new ReferenciasConsulta.Referencias(legislaturas, ufs, partidos, temas, categorias, tipos, situacoes,
                tiposEvento, orgaos);
    }

    @Override
    public ReferenciasConsulta.BuscaGlobal pesquisar(String texto, int limite) {
        String t = texto.trim();
        List<Refs.Item> deputados = jdbc.sql("""
                        SELECT d.id_camara::text, NULL, d.nome_parlamentar FROM core.deputado d
                         WHERE core.normalizar(d.nome_parlamentar) LIKE '%' || core.normalizar(:t) || '%'
                            OR core.normalizar(d.nome_parlamentar) % core.normalizar(:t)
                         ORDER BY COALESCE(d.legislatura_final, 0) DESC,
                                  similarity(core.normalizar(d.nome_parlamentar), core.normalizar(:t)) DESC
                         LIMIT :limite
                        """).param("t", t).param("limite", limite).query(ConsultaReferenciasAdapter::item).list();

        List<Refs.Item> proposicoes;
        Matcher m = IDENTIFICACAO.matcher(t);
        if (m.matches()) {
            Integer ano = m.group(3) == null ? null : Integer.valueOf(m.group(3).length() == 2 ? "20" + m.group(3) : m.group(3));
            proposicoes = jdbc.sql("""
                            SELECT pr.id_camara::text, tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa
                              FROM core.proposicao pr JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                             WHERE tp.sigla = upper(:sigla) AND pr.numero = :numero
                               AND (CAST(:ano AS smallint) IS NULL OR pr.ano = :ano)
                             ORDER BY pr.ano DESC LIMIT :limite
                            """)
                    .param("sigla", m.group(1)).param("numero", Integer.valueOf(m.group(2))).param("ano", ano)
                    .param("limite", limite).query(ConsultaReferenciasAdapter::item).list();
        } else {
            proposicoes = jdbc.sql("""
                            SELECT pr.id_camara::text, tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa
                              FROM core.proposicao pr JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                             WHERE pr.busca @@ websearch_to_tsquery('core.portugues', :t) AND tp.pode_virar_norma
                             ORDER BY ts_rank(pr.busca, websearch_to_tsquery('core.portugues', :t)) DESC,
                                      pr.data_apresentacao DESC
                             LIMIT :limite
                            """).param("t", t).param("limite", limite).query(ConsultaReferenciasAdapter::item).list();
        }

        List<Refs.Item> partidos = jdbc.sql("""
                        SELECT DISTINCT ON (p.sigla) p.id_camara::text, p.sigla, p.nome FROM core.partido p
                         WHERE upper(p.sigla) = upper(:t) OR core.normalizar(p.nome) LIKE '%' || core.normalizar(:t) || '%'
                         ORDER BY p.sigla, p.id_camara DESC LIMIT :limite
                        """).param("t", t).param("limite", limite).query(ConsultaReferenciasAdapter::item).list();
        List<Refs.Item> orgaos = jdbc.sql("""
                        SELECT o.id_camara::text, o.sigla, o.nome FROM core.orgao o
                         WHERE upper(o.sigla) = upper(:t) OR core.normalizar(o.nome) LIKE '%' || core.normalizar(:t) || '%'
                         ORDER BY upper(o.sigla) = upper(:t) DESC, o.data_fim IS NULL DESC, o.data_inicio DESC NULLS LAST
                         LIMIT :limite
                        """).param("t", t).param("limite", limite).query(ConsultaReferenciasAdapter::item).list();
        List<Refs.Item> frentes = jdbc.sql("""
                        SELECT f.id_camara::text, NULL, f.titulo FROM core.frente f
                         WHERE core.normalizar(f.titulo) LIKE '%' || core.normalizar(:t) || '%'
                         ORDER BY f.legislatura_id DESC, f.titulo LIMIT :limite
                        """).param("t", t).param("limite", limite).query(ConsultaReferenciasAdapter::item).list();
        String digitos = t.replaceAll("\\D", "");
        List<Refs.Item> fornecedores = jdbc.sql("""
                        SELECT f.id::text, f.cnpj_cpf, f.nome FROM core.fornecedor f
                         WHERE core.normalizar(f.nome) LIKE '%' || core.normalizar(:t) || '%'
                            OR (length(:digitos) >= 5 AND f.cnpj_cpf LIKE :digitos || '%')
                         ORDER BY f.nome LIMIT :limite
                        """).param("t", t).param("digitos", digitos).param("limite", limite)
                .query(ConsultaReferenciasAdapter::item).list();

        return new ReferenciasConsulta.BuscaGlobal(deputados, proposicoes, partidos, orgaos, frentes, fornecedores);
    }

    @Override
    public ReferenciasConsulta.SituacaoDados situacaoDados() {
        List<ReferenciasConsulta.UltimaCarga> cargas = jdbc.sql("""
                        SELECT DISTINCT ON (recurso, referencia_inicio)
                               recurso, extract(year FROM referencia_inicio)::int, concluida_em, linhas_gravadas,
                               id, origem, encode(hash_conteudo, 'hex')
                          FROM controle.carga WHERE status = 'CONCLUIDA'
                         ORDER BY recurso, referencia_inicio, id DESC
                        """)
                .query((rs, i) -> new ReferenciasConsulta.UltimaCarga(rs.getString(1), inteiroOuNull(rs, 2),
                        rs.getObject(3, OffsetDateTime.class), inteiroOuNull(rs, 4), rs.getInt(5), rs.getString(6),
                        rs.getString(7))).list();
        ReferenciasConsulta.Totais totais = jdbc.sql("""
                        SELECT (SELECT count(*) FROM core.deputado), (SELECT count(*) FROM core.proposicao),
                               (SELECT count(*) FROM core.votacao), (SELECT count(*) FROM core.voto),
                               (SELECT count(*) FROM core.despesa), (SELECT count(*) FROM core.evento)
                        """)
                .query((rs, i) -> new ReferenciasConsulta.Totais(rs.getLong(1), rs.getLong(2), rs.getLong(3),
                        rs.getLong(4), rs.getLong(5), rs.getLong(6))).single();
        ReferenciasConsulta.DatasDaBase datas = jdbc.sql("""
                        SELECT (SELECT max(data) FROM core.votacao),
                               (SELECT max(data_hora_inicio)::date FROM core.evento),
                               (SELECT max(ano) FROM leitura.gasto_mensal),
                               (SELECT max(extract(year FROM referencia_inicio))::int FROM controle.carga
                                 WHERE status = 'CONCLUIDA' AND recurso = 'proposicoes_tramitacoes')
                        """)
                .query((rs, i) -> new ReferenciasConsulta.DatasDaBase(rs.getObject(1, LocalDate.class),
                        rs.getObject(2, LocalDate.class), inteiroOuNull(rs, 3), inteiroOuNull(rs, 4))).single();
        return new ReferenciasConsulta.SituacaoDados(cargas, totais, datas);
    }

    @Override
    public ReferenciasConsulta.SituacaoCargas situacaoCargas() {
        OffsetDateTime atualizados = jdbc.sql(
                        "SELECT max(concluida_em) FROM controle.carga WHERE status = 'CONCLUIDA' AND fonte = 'ARQUIVO_ANUAL'")
                .query(OffsetDateTime.class).optional().orElse(null);
        // Por arquivo (recurso + URL), a carga mais recente que terminou: se foi recusada, ou se registrou aviso.
        List<Map.Entry<String, ReferenciasConsulta.Pendencia>> pendencias = jdbc.sql("""
                        WITH ultima AS (
                            SELECT DISTINCT ON (recurso, origem) recurso, origem, referencia_inicio, status, motivo,
                                   coalesce(erro, aviso) AS mensagem, aviso, coalesce(concluida_em, iniciada_em) AS quando
                              FROM controle.carga
                             WHERE fonte = 'ARQUIVO_ANUAL' AND status IN ('CONCLUIDA', 'RECUSADA')
                             ORDER BY recurso, origem, id DESC
                        ), boa AS (
                            SELECT recurso, origem, max(concluida_em) AS em
                              FROM controle.carga WHERE status = 'CONCLUIDA' GROUP BY recurso, origem
                        )
                        SELECT u.status, u.recurso, extract(year FROM u.referencia_inicio)::int, u.quando, u.motivo,
                               u.mensagem, b.em
                          FROM ultima u LEFT JOIN boa b USING (recurso, origem)
                         WHERE u.status = 'RECUSADA' OR u.aviso IS NOT NULL
                         ORDER BY u.quando DESC
                        """)
                .query((rs, i) -> Map.entry(rs.getString(1), new ReferenciasConsulta.Pendencia(rs.getString(2),
                        inteiroOuNull(rs, 3), rs.getObject(4, OffsetDateTime.class), rs.getString(5), rs.getString(6),
                        rs.getObject(7, OffsetDateTime.class)))).list();
        return new ReferenciasConsulta.SituacaoCargas(atualizados,
                pendencias.stream().filter(p -> p.getKey().equals("RECUSADA")).map(Map.Entry::getValue).toList(),
                pendencias.stream().filter(p -> p.getKey().equals("CONCLUIDA")).map(Map.Entry::getValue).toList());
    }

    @Override
    public List<ReferenciasConsulta.Carga> cargasRecentes(int limite) {
        return jdbc.sql("""
                        SELECT id, fonte, recurso, origem, status, iniciada_em, concluida_em, linhas_lidas,
                               linhas_gravadas, erro
                          FROM controle.carga ORDER BY id DESC LIMIT :limite
                        """)
                .param("limite", limite)
                .query((rs, i) -> new ReferenciasConsulta.Carga(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getObject(6, OffsetDateTime.class),
                        rs.getObject(7, OffsetDateTime.class), inteiroOuNull(rs, 8), inteiroOuNull(rs, 9),
                        rs.getString(10))).list();
    }

    @Override
    public int legislaturaAtual() {
        return jdbc.sql("SELECT COALESCE(max(id), 57) FROM core.legislatura WHERE data_inicio <= current_date")
                .query(Integer.class).single();
    }

    private List<Refs.Item> itens(String sql) {
        return jdbc.sql(sql).query(ConsultaReferenciasAdapter::item).list();
    }

    private static Refs.Item item(ResultSet rs, int i) throws SQLException {
        return new Refs.Item(rs.getString(1), rs.getString(2), rs.getString(3));
    }
}
