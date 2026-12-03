package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.port.account.EmailLogPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

/** Implements the e-mail log port, the basis of the daily sending cap. */
@Component
public class EmailLogAdapter implements EmailLogPort {

    private final JdbcClient jdbc;

    public EmailLogAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Own transaction: the sending happened (or failed) even if the operation that requested it is rolled back. */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void register(Long userId, String kind, Situation situation) {
        jdbc.sql("INSERT INTO conta.envio_email (usuario_id, tipo, situacao) VALUES (:u, :t, :s)")
            .param("u", userId)
            .param("t", kind)
            .param("s", situation.code())
            .update();
    }

    @Override
    public int deleteBefore(OffsetDateTime beforeTime) {
        return jdbc.sql("DELETE FROM conta.envio_email WHERE enviado_em < :a").param("a", beforeTime).update();
    }

    @Override
    public int sentSince(OffsetDateTime since) {
        return jdbc.sql("SELECT count(*) FROM conta.envio_email WHERE situacao = 'ENVIADO' AND enviado_em >= :d")
                .param("d", since).query(Integer.class).single();
    }
}
