package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.model.PerfilUso;
import br.dev.gfmachado.nexopublico.core.model.PerfilUsuario;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class UsuarioAdapter implements UsuarioPorta {

    private static final String COLUNAS = "id, email, criado_em, ultima_entrada, senha_hash, nome, nascimento, uf, perfil";
    private static final RowMapper<ComSenha> LINHA = (rs, i) -> new ComSenha(
            new Usuario(rs.getLong(1), rs.getString(2), rs.getObject(3, OffsetDateTime.class),
                    rs.getObject(4, OffsetDateTime.class),
                    rs.getString(9) == null ? null
                            : new PerfilUsuario(rs.getString(6), rs.getObject(7, LocalDate.class), rs.getString(8), PerfilUso.valueOf(rs.getString(9)))),
            rs.getString(5));

    private final JdbcClient jdbc;

    public UsuarioAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ComSenha> porEmail(String chaveEmail) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.usuario WHERE lower(email) = :e").param("e", chaveEmail)
                .query(LINHA).optional();
    }

    @Override
    public Optional<ComSenha> porId(long id) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.usuario WHERE id = :id").param("id", id).query(LINHA).optional();
    }

    @Override
    public Optional<Long> criar(String email, String senhaHash, PerfilUsuario perfil) {
        return jdbc.sql("""
                        INSERT INTO conta.usuario (email, senha_hash, nome, nascimento, uf, perfil) VALUES (:e, :s, :n, :d, :u, :p)
                        ON CONFLICT DO NOTHING RETURNING id
                        """)
                .param("e", email).param("s", senhaHash).param("n", perfil.nome()).param("d", perfil.nascimento())
                .param("u", perfil.uf()).param("p", perfil.perfil().name()).query(Long.class).optional();
    }

    @Override
    public void atualizarPerfil(long id, PerfilUsuario perfil) {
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
    public List<Usuario> semAvisoEInativasDesde(OffsetDateTime limite) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.usuario WHERE ultima_entrada < :l AND aviso_inatividade_em IS NULL")
                .param("l", limite).query(LINHA).list().stream().map(ComSenha::usuario).toList();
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
