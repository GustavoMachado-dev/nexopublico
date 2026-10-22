package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.port.conta.TentativaSenhaPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Component
public class TentativaSenhaAdapter implements TentativaSenhaPorta {

    private final JdbcClient jdbc;

    public TentativaSenhaAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Transação própria: a tentativa fica registrada mesmo que a entrada termine em erro (401). */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(Long usuarioId, String ipChave) {
        jdbc.sql("INSERT INTO conta.tentativa_senha (usuario_id, ip_chave) VALUES (:u, :ip)")
                .param("u", usuarioId).param("ip", ipChave).update();
    }

    @Override
    public int doUsuarioDesde(long usuarioId, OffsetDateTime desde) {
        return jdbc.sql("SELECT count(*) FROM conta.tentativa_senha WHERE usuario_id = :u AND em >= :d")
                .param("u", usuarioId).param("d", desde).query(Integer.class).single();
    }

    @Override
    public int doIpDesde(String ipChave, OffsetDateTime desde) {
        return jdbc.sql("SELECT count(*) FROM conta.tentativa_senha WHERE ip_chave = :ip AND em >= :d")
                .param("ip", ipChave).param("d", desde).query(Integer.class).single();
    }

    @Override
    public void limparDoUsuario(long usuarioId) {
        jdbc.sql("DELETE FROM conta.tentativa_senha WHERE usuario_id = :u").param("u", usuarioId).update();
    }

    @Override
    public int apagarAntesDe(OffsetDateTime antesDe) {
        return jdbc.sql("DELETE FROM conta.tentativa_senha WHERE em < :a").param("a", antesDe).update();
    }
}
