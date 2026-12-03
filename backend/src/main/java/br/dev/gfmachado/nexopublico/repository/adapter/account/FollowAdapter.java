package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.model.FollowTargetType;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Implements the follow port: followed items of an account and their alert watermarks. */
@Component
public class FollowAdapter implements FollowPort {

    /** Display name; the target is only converted to a number in its own type's branch (the Plenary's is empty). */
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
                   s.criado_em, s.marca_votacao, s.marca_proposicao, s.marca_tramitacao,
                   CASE WHEN s.tipo = 'DEPUTADO' THEN (SELECT d.sexo FROM core.deputado d WHERE d.id_camara = CAST(s.alvo AS integer)) END
              FROM conta.seguimento s
            """;
    private static final RowMapper<Follow> LINE = (rs, i) -> new Follow(
        rs.getLong(1), 
        FollowTargetType.fromCode(rs.getString(2)),
        rs.getString(3), 
        rs.getString(4), 
        rs.getObject(5, OffsetDateTime.class), 
        rs.getInt(6), 
        rs.getInt(7), 
        rs.getInt(8),
        rs.getString(9)
    );

    private final JdbcClient jdbc;

    public FollowAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean targetExists(FollowTargetType kind, String target) {
        String sql = switch (kind) {
            case DEPUTY     -> "SELECT EXISTS (SELECT 1 FROM core.deputado WHERE id_camara = :a)";
            case PROPOSAL   -> "SELECT EXISTS (SELECT 1 FROM core.proposicao WHERE id_camara = :a)";
            case THEME      -> "SELECT EXISTS (SELECT 1 FROM core.tema WHERE cod_camara = :a)";
            case PLENARY    -> null;
        };
        if (sql == null) return true;

        return jdbc.sql(sql).param("a", Integer.parseInt(target)).query(Boolean.class).single();
    }

    @Override
    @Transactional
    public boolean follow(long userId, FollowTargetType kind, String target, int limit) {
        // Locks the account's row: a concurrent follow of the same account waits here until this one commits.
        jdbc.sql("SELECT id FROM conta.usuario WHERE id = :u FOR NO KEY UPDATE")
                .param("u", userId)
                .query(Long.class)
        .optional();

        if (find(userId, kind, target).isPresent()) {
            return true;
        }

        if (count(userId) >= limit) {
            return false;
        }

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
                .param("u", userId)
                .param("t", kind.code())
                .param("a", target)
        .update();
        return true;
    }

    @Override
    public void unfollow(long userId, FollowTargetType kind, String target) {
        jdbc.sql("DELETE FROM conta.seguimento WHERE usuario_id = :u AND tipo = :t AND alvo = :a")
            .param("u", userId)
            .param("t", kind.code())
            .param("a", target)
        .update();
    }

    @Override
    public int count(long userId) {
        return jdbc.sql("SELECT count(*) FROM conta.seguimento WHERE usuario_id = :u")
                    .param("u", userId)
                    .query(Integer.class)
        .single();
    }

    @Override
    public List<Follow> list(long userId) {
        return jdbc.sql(SELECT + " WHERE s.usuario_id = :u ORDER BY s.criado_em DESC, s.tipo, s.alvo")
                    .param("u", userId)
                    .query(LINE)
        .list();
    }

    @Override
    public Optional<Follow> find(long userId, FollowTargetType kind, String target) {
        return jdbc.sql(SELECT + " WHERE s.usuario_id = :u AND s.tipo = :t AND s.alvo = :a")
                .param("u", userId)
                .param("t", kind.code())
                .param("a", target)
                .query(LINE)
        .optional();
    }
}
