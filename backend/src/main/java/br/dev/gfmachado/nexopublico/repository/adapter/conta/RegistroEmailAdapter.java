package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.port.conta.RegistroEmailPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Component
public class RegistroEmailAdapter implements RegistroEmailPorta {

    private final JdbcClient jdbc;

    public RegistroEmailAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Transação própria: o envio aconteceu (ou falhou) mesmo que a operação que o pediu seja desfeita. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(Long usuarioId, String tipo, Situacao situacao) {
        jdbc.sql("INSERT INTO conta.envio_email (usuario_id, tipo, situacao) VALUES (:u, :t, :s)")
                .param("u", usuarioId).param("t", tipo).param("s", situacao.name()).update();
    }

    @Override
    public int apagarAntesDe(OffsetDateTime antesDe) {
        return jdbc.sql("DELETE FROM conta.envio_email WHERE enviado_em < :a").param("a", antesDe).update();
    }

    @Override
    public int enviadosDesde(OffsetDateTime desde) {
        return jdbc.sql("SELECT count(*) FROM conta.envio_email WHERE situacao = 'ENVIADO' AND enviado_em >= :d")
                .param("d", desde).query(Integer.class).single();
    }
}
