package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.model.FrequenciaAlertas;
import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.model.TipoSeguimento;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class SeguimentoAdapter implements SeguimentoPorta {

    /** Nome para exibir; o alvo só é convertido para número no ramo do próprio tipo (o do Plenário é vazio). */
    private static final String SELECT = """
            SELECT s.usuario_id, s.tipo, s.alvo,
                   CASE s.tipo
                     WHEN 'DEPUTADO'   THEN (SELECT d.nome_parlamentar FROM core.deputado d WHERE d.id_camara = CAST(s.alvo AS integer))
                     WHEN 'PROPOSICAO' THEN (SELECT tp.sigla || ' ' || p.numero || '/' || p.ano
                                               FROM core.proposicao p JOIN core.tipo_proposicao tp ON tp.id = p.tipo_proposicao_id
                                              WHERE p.id_camara = CAST(s.alvo AS integer))
                     WHEN 'TEMA'       THEN (SELECT t.nome FROM core.tema t WHERE t.cod_camara = CAST(s.alvo AS integer))
                     ELSE 'Votações do Plenário'
                   END,
                   s.criado_em, s.marca_votacao, s.marca_proposicao, s.marca_tramitacao
              FROM conta.seguimento s
            """;
    private static final RowMapper<Seguimento> LINHA = (rs, i) -> new Seguimento(rs.getLong(1), TipoSeguimento.valueOf(rs.getString(2)),
            rs.getString(3), rs.getString(4), rs.getObject(5, OffsetDateTime.class), rs.getInt(6), rs.getInt(7), rs.getInt(8));

    private final JdbcClient jdbc;

    public SeguimentoAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean alvoExiste(TipoSeguimento tipo, String alvo) {
        String sql = switch (tipo) {
            case DEPUTADO -> "SELECT EXISTS (SELECT 1 FROM core.deputado WHERE id_camara = :a)";
            case PROPOSICAO -> "SELECT EXISTS (SELECT 1 FROM core.proposicao WHERE id_camara = :a)";
            case TEMA -> "SELECT EXISTS (SELECT 1 FROM core.tema WHERE cod_camara = :a)";
            case PLENARIO -> null;
        };
        if (sql == null) return true;
        return jdbc.sql(sql).param("a", Integer.parseInt(alvo)).query(Boolean.class).single();
    }

    @Override
    public void seguir(long usuarioId, TipoSeguimento tipo, String alvo) {
        jdbc.sql("""
                        INSERT INTO conta.seguimento (usuario_id, tipo, alvo, marca_votacao, marca_proposicao, marca_tramitacao)
                        SELECT :u, :t, :a,
                               (SELECT coalesce(max(id), 0) FROM core.votacao),
                               (SELECT coalesce(max(id), 0) FROM core.proposicao),
                               CASE WHEN :t = 'PROPOSICAO' THEN
                                   (SELECT coalesce(max(tr.sequencia), 0) FROM core.tramitacao tr
                                      JOIN core.proposicao p ON p.id = tr.proposicao_id
                                     WHERE p.id_camara = CAST(NULLIF(:a, '') AS integer))
                               ELSE 0 END
                        ON CONFLICT DO NOTHING
                        """)
                .param("u", usuarioId).param("t", tipo.name()).param("a", alvo).update();
    }

    @Override
    public void deixarDeSeguir(long usuarioId, TipoSeguimento tipo, String alvo) {
        jdbc.sql("DELETE FROM conta.seguimento WHERE usuario_id = :u AND tipo = :t AND alvo = :a")
                .param("u", usuarioId).param("t", tipo.name()).param("a", alvo).update();
    }

    @Override
    public int contar(long usuarioId) {
        return jdbc.sql("SELECT count(*) FROM conta.seguimento WHERE usuario_id = :u").param("u", usuarioId).query(Integer.class).single();
    }

    @Override
    public List<Seguimento> listar(long usuarioId) {
        return jdbc.sql(SELECT + " WHERE s.usuario_id = :u ORDER BY s.criado_em DESC, s.tipo, s.alvo").param("u", usuarioId).query(LINHA).list();
    }

    @Override
    public Optional<Seguimento> buscar(long usuarioId, TipoSeguimento tipo, String alvo) {
        return jdbc.sql(SELECT + " WHERE s.usuario_id = :u AND s.tipo = :t AND s.alvo = :a")
                .param("u", usuarioId).param("t", tipo.name()).param("a", alvo).query(LINHA).optional();
    }

    @Override
    public FrequenciaAlertas frequencia(long usuarioId) {
        return FrequenciaAlertas.valueOf(jdbc.sql("SELECT frequencia_alertas FROM conta.usuario WHERE id = :u")
                .param("u", usuarioId).query(String.class).single());
    }

    @Override
    public void definirFrequencia(long usuarioId, FrequenciaAlertas frequencia) {
        jdbc.sql("UPDATE conta.usuario SET frequencia_alertas = :f WHERE id = :u").param("f", frequencia.name()).param("u", usuarioId).update();
    }

    @Override
    public List<Destinatario> destinatarios() {
        return jdbc.sql("""
                        SELECT u.id, u.email, u.frequencia_alertas, u.alertas_verificados_em
                          FROM conta.usuario u
                         WHERE u.frequencia_alertas <> 'NENHUMA'
                           AND EXISTS (SELECT 1 FROM conta.seguimento s WHERE s.usuario_id = u.id)
                         ORDER BY u.id
                        """)
                .query((rs, i) -> new Destinatario(rs.getLong(1), rs.getString(2), FrequenciaAlertas.valueOf(rs.getString(3)),
                        rs.getObject(4, OffsetDateTime.class)))
                .list();
    }

    @Override
    public void avancar(long usuarioId, TipoSeguimento tipo, String alvo, int marcaVotacao, int marcaProposicao, int marcaTramitacao) {
        jdbc.sql("""
                        UPDATE conta.seguimento
                           SET marca_votacao = greatest(marca_votacao, :v), marca_proposicao = greatest(marca_proposicao, :p),
                               marca_tramitacao = greatest(marca_tramitacao, :tr)
                         WHERE usuario_id = :u AND tipo = :t AND alvo = :a
                        """)
                .param("v", marcaVotacao).param("p", marcaProposicao).param("tr", marcaTramitacao)
                .param("u", usuarioId).param("t", tipo.name()).param("a", alvo).update();
    }

    @Override
    public void marcarVerificacao(long usuarioId) {
        jdbc.sql("UPDATE conta.usuario SET alertas_verificados_em = now() WHERE id = :u").param("u", usuarioId).update();
    }
}
