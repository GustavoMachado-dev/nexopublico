package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.port.account.ReportPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class ReportAdapter implements ReportPort {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Report.DataSlice>> RECORTES = new TypeReference<>() {};
    private static final TypeReference<Map<String, Long>> USO = new TypeReference<>() {};

    private final JdbcClient jdbc;

    public ReportAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long salvar(long usuarioId, Report r) {
        return jdbc.sql("""
                        INSERT INTO conta.relatorio (usuario_id, titulo, pedido, recortes, modelo, esforco, versao_sistema, texto, uso)
                        VALUES (:u, :t, :p, CAST(:r AS jsonb), :m, :e, :v, :x, CAST(:uso AS jsonb))
                        RETURNING id
                        """)
                .param("u", usuarioId).param("t", r.titulo()).param("p", r.pedido()).param("r", JSON.writeValueAsString(r.recortes()))
                .param("m", r.modelo()).param("e", r.esforco()).param("v", r.versaoSistema()).param("x", r.texto())
                .param("uso", r.uso() == null ? null : JSON.writeValueAsString(r.uso()))
                .query(Long.class).single();
    }

    @Override
    public int contar(long usuarioId) {
        return jdbc.sql("SELECT count(*) FROM conta.relatorio WHERE usuario_id = :u").param("u", usuarioId).query(Integer.class).single();
    }

    @Override
    public List<Report.Summary> listar(long usuarioId) {
        return jdbc.sql("SELECT id, titulo, modelo, criado_em FROM conta.relatorio WHERE usuario_id = :u ORDER BY criado_em DESC, id DESC")
                .param("u", usuarioId)
                .query((rs, i) -> new Report.Summary(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4, OffsetDateTime.class)))
                .list();
    }

    @Override
    public Optional<Report> buscar(long usuarioId, long id) {
        return jdbc.sql("""
                        SELECT id, titulo, pedido, recortes::text, modelo, esforco, versao_sistema, texto, uso::text, criado_em
                          FROM conta.relatorio WHERE usuario_id = :u AND id = :id
                        """)
                .param("u", usuarioId).param("id", id)
                .query((rs, i) -> new Report(rs.getLong(1), rs.getString(2), rs.getString(3), JSON.readValue(rs.getString(4), RECORTES),
                        rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8),
                        rs.getString(9) == null ? null : JSON.readValue(rs.getString(9), USO), rs.getObject(10, OffsetDateTime.class)))
                .optional();
    }

    @Override
    public boolean excluir(long usuarioId, long id) {
        return jdbc.sql("DELETE FROM conta.relatorio WHERE usuario_id = :u AND id = :id").param("u", usuarioId).param("id", id).update() == 1;
    }
}
