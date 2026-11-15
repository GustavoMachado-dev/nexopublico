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

@Component
public class UserAdapter implements UserPort {

    private static final String COLUNAS = "id, email, criado_em, ultima_entrada, senha_hash, nome, nascimento, uf, perfil, aceite_versao, aceite_em";
    private static final RowMapper<WithPassword> LINHA = (rs, i) -> new WithPassword(
            new User(rs.getLong(1), rs.getString(2), rs.getObject(3, OffsetDateTime.class),
                    rs.getObject(4, OffsetDateTime.class),
                    rs.getString(9) == null ? null
                            : new UserProfile(rs.getString(6), rs.getObject(7, LocalDate.class), rs.getString(8), UsageProfile.valueOf(rs.getString(9))),
                    rs.getString(10), rs.getObject(11, OffsetDateTime.class)),
            rs.getString(5));

    private final JdbcClient jdbc;

    public UserAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<WithPassword> porEmail(String chaveEmail) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.usuario WHERE lower(email) = :e").param("e", chaveEmail)
                .query(LINHA).optional();
    }

    @Override
    public Optional<WithPassword> porId(long id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.usuario WHERE id = :id").param("id", id).query(LINHA).optional();
    }

    @Override
    public Optional<Long> criar(String email, String senhaHash, UserProfile perfil, String aceiteVersao, OffsetDateTime aceiteEm) {
        return jdbc.sql("""
                        INSERT INTO conta.usuario (email, senha_hash, nome, nascimento, uf, perfil, aceite_versao, aceite_em)
                        VALUES (:e, :s, :n, :d, :u, :p, :v, :a)
                        ON CONFLICT DO NOTHING RETURNING id
                        """)
                .param("e", email).param("s", senhaHash).param("n", perfil.nome()).param("d", perfil.nascimento())
                .param("u", perfil.uf()).param("p", perfil.perfil().name()).param("v", aceiteVersao).param("a", aceiteEm)
                .query(Long.class).optional();
    }

    @Override
    public void registrarAceite(long id, String versao) {
        jdbc.sql("UPDATE conta.usuario SET aceite_versao = :v, aceite_em = now() WHERE id = :id").param("v", versao).param("id", id).update();
    }

    @Override
    public Map<String, Long> contarPor(String agrupamento, LocalDate hoje) {
        return contarPor(agrupamento, hoje, null);
    }

    @Override
    public Map<String, Long> contarPor(String agrupamento, LocalDate hoje, AccountFeatureUsage acao) {
        String filtro = acao == null ? "true" : switch (acao) {
            case ALERTAS -> "u.frequencia_alertas <> 'NENHUMA' AND EXISTS (SELECT 1 FROM conta.seguimento s WHERE s.usuario_id = u.id)";
            case RELATORIOS -> "EXISTS (SELECT 1 FROM conta.relatorio r WHERE r.usuario_id = u.id)";
            case CHAVES -> "EXISTS (SELECT 1 FROM conta.chave_api k WHERE k.usuario_id = u.id AND k.revogada_em IS NULL)";
        };
        String grupo = switch (agrupamento) {
            case "uf" -> "uf";
            case "perfil" -> "perfil";
            case "faixa" -> """
                    CASE WHEN idade < 25 THEN '18-24' WHEN idade < 35 THEN '25-34' WHEN idade < 45 THEN '35-44'
                         WHEN idade < 60 THEN '45-59' ELSE '60+' END""";
            default -> throw new IllegalArgumentException(agrupamento);
        };
        Map<String, Long> contagem = new LinkedHashMap<>();
        jdbc.sql("""
                        SELECT %s AS grupo, count(*) FROM (
                            SELECT u.uf, u.perfil, date_part('year', age(:hoje, u.nascimento))::int AS idade
                              FROM conta.usuario u WHERE u.perfil IS NOT NULL AND %s) c
                         GROUP BY 1 ORDER BY 2 DESC, 1
                        """.formatted(grupo, filtro))
                .param("hoje", hoje)
                .query((rs, i) -> contagem.put(rs.getString(1), rs.getLong(2))).list();
        return contagem;
    }

    @Override
    public void atualizarPerfil(long id, UserProfile perfil) {
        jdbc.sql("UPDATE conta.usuario SET nome = :n, nascimento = :d, uf = :u, perfil = :p WHERE id = :id")
                .param("n", perfil.nome()).param("d", perfil.nascimento()).param("u", perfil.uf()).param("p", perfil.perfil().name())
                .param("id", id).update();
    }

    @Override
    public void registrarEntrada(long id) {
        jdbc.sql("UPDATE conta.usuario SET ultima_entrada = now(), aviso_inatividade_em = NULL WHERE id = :id")
                .param("id", id).update();
    }

    @Override
    public void trocarSenha(long id, String senhaHash) {
        jdbc.sql("UPDATE conta.usuario SET senha_hash = :s, senha_trocada_em = now() WHERE id = :id")
                .param("s", senhaHash).param("id", id).update();
    }

    @Override
    public boolean trocarEmail(long id, String email) {
        try {
            return jdbc.sql("UPDATE conta.usuario SET email = :e WHERE id = :id").param("e", email).param("id", id).update() == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public void excluir(long id) {
        jdbc.sql("DELETE FROM conta.usuario WHERE id = :id").param("id", id).update();
    }

    @Override
    public List<User> semAvisoEInativasDesde(OffsetDateTime limite) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.usuario WHERE ultima_entrada < :l AND aviso_inatividade_em IS NULL")
                .param("l", limite).query(LINHA).list().stream().map(WithPassword::usuario).toList();
    }

    @Override
    public void marcarAvisoInatividade(long id) {
        jdbc.sql("UPDATE conta.usuario SET aviso_inatividade_em = now() WHERE id = :id").param("id", id).update();
    }

    @Override
    public int excluirInativasAvisadasAntesDe(OffsetDateTime avisoAntesDe) {
        return jdbc.sql("""
                        DELETE FROM conta.usuario
                         WHERE aviso_inatividade_em < :a AND ultima_entrada < aviso_inatividade_em
                        """)
                .param("a", avisoAntesDe).update();
    }
}
