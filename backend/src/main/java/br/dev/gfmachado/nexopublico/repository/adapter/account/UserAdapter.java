package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.model.AccountFeatureUsage;
import br.dev.gfmachado.nexopublico.core.model.UsageProfile;
import br.dev.gfmachado.nexopublico.core.model.UserProfile;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Implements the user port: accounts, terms acceptance and the aggregated public statistics. */
@Component
public class UserAdapter implements UserPort {

    private static final String COLUMNS = "id, email, criado_em, ultima_entrada, senha_hash, nome, nascimento, uf, perfil, aceite_versao, aceite_em";
    
    private static final RowMapper<WithPassword> LINE = (rs, i) -> new WithPassword(
            (new User(
                rs.getLong(1), 
                rs.getString(2), 
                rs.getObject(3, OffsetDateTime.class),
                rs.getObject(4, OffsetDateTime.class),
                rs.getString(9) == null ? null : new UserProfile(
                        rs.getString(6), 
                        rs.getObject(7, LocalDate.class), 
                        rs.getString(8), 
                        UsageProfile.fromCode(rs.getString(9))
                ),
                rs.getString(10), 
                rs.getObject(11, OffsetDateTime.class)
            )),
            (rs.getString(5))
    );

    private final JdbcClient jdbc;

    public UserAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<WithPassword> byEmail(String emailKey) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM conta.usuario WHERE lower(email) = :e")
                    .param("e", emailKey)
                    .query(LINE)
        .optional();
    }

    @Override
    public Optional<WithPassword> byId(long id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM conta.usuario WHERE id = :id")
                    .param("id", id)
                    .query(LINE)
        .optional();
    }

    @Override
    public Optional<Long> create(String email, String passwordHash, UserProfile profile, String acceptanceVersion, OffsetDateTime acceptedAt) {
        return jdbc.sql("""
                        INSERT INTO conta.usuario (email, senha_hash, nome, nascimento, uf, perfil, aceite_versao, aceite_em)
                        VALUES (:e, :s, :n, :d, :u, :p, :v, :a)
                        ON CONFLICT DO NOTHING RETURNING id
                        """)
                .param("e", email)
                .param("s", passwordHash)
                .param("n", profile.name())
                .param("d", profile.birth())
                .param("u", profile.stateCode())
                .param("p", profile.profile().code())
                .param("v", acceptanceVersion)
                .param("a", acceptedAt)
                .query(Long.class)
        .optional();
    }

    @Override
    public void registerAcceptance(long id, String version) {
        jdbc.sql("UPDATE conta.usuario SET aceite_versao = :v, aceite_em = now() WHERE id = :id")
            .param("v", version)
            .param("id", id)
        .update();
    }

    @Override
    public Map<String, Long> countBy(String grouping, LocalDate today) {
        return countBy(grouping, today, null);
    }

    @Override
    public Map<String, Long> countBy(String grouping, LocalDate today, AccountFeatureUsage action) {
        String filter = action == null ? "true" : switch (action) {
            case ALERTS     -> "EXISTS (SELECT 1 FROM conta.seguimento s WHERE s.usuario_id = u.id)";
            case API_KEYS   -> "EXISTS (SELECT 1 FROM conta.chave_api k WHERE k.usuario_id = u.id AND k.revogada_em IS NULL)";
        };

        String group = switch (grouping) {
            case "uf"       -> "uf";
            case "perfil"   -> "perfil";
            case "faixa"    -> """
                    CASE WHEN idade < 25 THEN '18-24' WHEN idade < 35 THEN '25-34' WHEN idade < 45 THEN '35-44'
                         WHEN idade < 60 THEN '45-59' ELSE '60+' END""";

            default -> throw new IllegalArgumentException(grouping);
        };

        Map<String, Long> counted = new LinkedHashMap<>();

        jdbc.sql("""
                        SELECT %s AS grupo, count(*) FROM (
                            SELECT u.uf, u.perfil, date_part('year', age(:hoje, u.nascimento))::int AS idade
                              FROM conta.usuario u WHERE u.perfil IS NOT NULL AND %s) c
                         GROUP BY 1 ORDER BY 2 DESC, 1
                """.formatted(group, filter))
            .param("hoje", today)
            .query(
                (rs, i) -> counted.put(
                    rs.getString(1), 
                    rs.getLong(2)
                )
            ).list();
        return counted;
    }

    @Override
    public void updateProfile(long id, UserProfile profile) {
        jdbc.sql("UPDATE conta.usuario SET nome = :n, nascimento = :d, uf = :u, perfil = :p WHERE id = :id")
                .param("n", profile.name())
                .param("d", profile.birth())
                .param("u", profile.stateCode())
                .param("p", profile.profile().code())
                .param("id", id)
        .update();
    }

    @Override
    public void recordSignIn(long id) {
        jdbc.sql("UPDATE conta.usuario SET ultima_entrada = now(), aviso_inatividade_em = NULL WHERE id = :id")
                .param("id", id)
        .update();
    }

    @Override
    public void changePassword(long id, String passwordHash) {
        jdbc.sql("UPDATE conta.usuario SET senha_hash = :s, senha_trocada_em = now() WHERE id = :id")
                .param("s", passwordHash)
                .param("id", id)
        .update();
    }

    @Override
    public boolean changeEmail(long id, String email) {
        try {
            return jdbc.sql("UPDATE conta.usuario SET email = :e WHERE id = :id")
                        .param("e", email)
                        .param("id", id)
            .update() == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public void remove(long id) {
        jdbc.sql("DELETE FROM conta.usuario WHERE id = :id").param("id", id).update();
    }

    @Override
    public List<User> unnotifiedAndInactiveSince(OffsetDateTime limit) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM conta.usuario WHERE ultima_entrada < :l AND aviso_inatividade_em IS NULL")
                .param("l", limit)
                .query(LINE)
                .list()
                .stream()
                .map(WithPassword::user)
        .toList();
    }

    @Override
    public void markInactivityNotice(long id) {
        jdbc.sql("UPDATE conta.usuario SET aviso_inatividade_em = now() WHERE id = :id")
            .param("id", id)
        .update();
    }

    @Override
    public int deleteInactiveNotifiedBefore(OffsetDateTime noticeBefore) {
        return jdbc.sql("""
                        DELETE FROM conta.usuario
                         WHERE aviso_inatividade_em < :a AND ultima_entrada < aviso_inatividade_em
                        """)
                .param("a", noticeBefore)
        .update();
    }
}
