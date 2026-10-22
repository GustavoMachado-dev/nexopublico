package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.port.conta.CadastroPendentePorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import br.dev.gfmachado.nexopublico.core.model.PerfilUso;
import br.dev.gfmachado.nexopublico.core.model.PerfilUsuario;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;

@Component
public class CadastroPendenteAdapter implements CadastroPendentePorta {

    private final JdbcClient jdbc;

    public CadastroPendenteAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void salvar(String chaveEmail, String email, String senhaHash, PerfilUsuario perfil, String aceiteVersao,
                       byte[] codigoHash, OffsetDateTime expiraEm) {
        jdbc.sql("""
                        INSERT INTO conta.cadastro_pendente (email, email_exibicao, senha_hash, nome, nascimento, uf, perfil,
                                                             aceite_versao, aceite_em, codigo_hash, expira_em)
                        VALUES (:c, :e, :s, :n, :d, :u, :p, :v, now(), :h, :x)
                        ON CONFLICT (email) DO UPDATE SET email_exibicao = EXCLUDED.email_exibicao,
                            senha_hash = EXCLUDED.senha_hash, nome = EXCLUDED.nome, nascimento = EXCLUDED.nascimento,
                            uf = EXCLUDED.uf, perfil = EXCLUDED.perfil, aceite_versao = EXCLUDED.aceite_versao,
                            aceite_em = EXCLUDED.aceite_em, codigo_hash = EXCLUDED.codigo_hash, tentativas = 0,
                            expira_em = EXCLUDED.expira_em
                        """)
                .param("c", chaveEmail).param("e", email).param("s", senhaHash)
                .param("n", perfil.nome()).param("d", perfil.nascimento()).param("u", perfil.uf()).param("p", perfil.perfil().name())
                .param("v", aceiteVersao).param("h", codigoHash).param("x", expiraEm)
                .update();
    }

    @Override
    public Optional<Pendente> buscar(String chaveEmail) {
        return jdbc.sql("""
                        SELECT email, email_exibicao, senha_hash, nome, nascimento, uf, perfil, aceite_versao, aceite_em,
                               codigo_hash, tentativas, expira_em
                          FROM conta.cadastro_pendente WHERE email = :c
                        """)
                .param("c", chaveEmail)
                .query((rs, i) -> new Pendente(rs.getString(1), rs.getString(2), rs.getString(3),
                        new PerfilUsuario(rs.getString(4), rs.getObject(5, LocalDate.class), rs.getString(6), PerfilUso.valueOf(rs.getString(7))),
                        rs.getString(8), rs.getObject(9, OffsetDateTime.class),
                        rs.getBytes(10), rs.getInt(11), rs.getObject(12, OffsetDateTime.class)))
                .optional();
    }

    @Override
    public void contarTentativa(String chaveEmail) {
        jdbc.sql("UPDATE conta.cadastro_pendente SET tentativas = tentativas + 1 WHERE email = :c").param("c", chaveEmail).update();
    }

    @Override
    public void apagar(String chaveEmail) {
        jdbc.sql("DELETE FROM conta.cadastro_pendente WHERE email = :c").param("c", chaveEmail).update();
    }

    @Override
    public int apagarExpirados(OffsetDateTime antesDe) {
        return jdbc.sql("DELETE FROM conta.cadastro_pendente WHERE expira_em < :a").param("a", antesDe).update();
    }
}
