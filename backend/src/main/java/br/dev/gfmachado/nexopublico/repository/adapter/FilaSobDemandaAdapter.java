package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.port.FilaSobDemandaPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Cada operação na sua transação: a fila é escrita a partir de requisições somente leitura. */
@Component
public class FilaSobDemandaAdapter implements FilaSobDemandaPorta {

    private static final int TAMANHO_MAXIMO_ERRO = 2000;

    private final JdbcClient jdbc;

    public FilaSobDemandaAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Solicitacao solicitar(String recurso, String idExterno, int maximoPendentes, boolean podeEnfileirar) {
        boolean falhouRecente = jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM controle.fila_sob_demanda
                                        WHERE recurso = :r AND id_externo = :id AND status = 'FALHOU'
                                          AND processado_em > now() - interval '24 hours')
                        """)
                .param("r", recurso).param("id", idExterno).query(Boolean.class).single();
        if (falhouRecente) return Solicitacao.FALHOU_RECENTEMENTE;
        boolean naFila = jdbc.sql("""
                        SELECT EXISTS (SELECT 1 FROM controle.fila_sob_demanda
                                        WHERE recurso = :r AND id_externo = :id AND status IN ('PENDENTE', 'PROCESSANDO'))
                        """)
                .param("r", recurso).param("id", idExterno).query(Boolean.class).single();
        if (naFila) return Solicitacao.JA_NA_FILA;
        if (!podeEnfileirar) return Solicitacao.SEM_COTA;
        // O teto é conferido no próprio INSERT; dois pedidos simultâneos podem passá-lo em um, o que não importa.
        int inseridos = jdbc.sql("""
                        INSERT INTO controle.fila_sob_demanda (recurso, id_externo)
                        SELECT :r, :id
                         WHERE (SELECT count(*) FROM controle.fila_sob_demanda WHERE status = 'PENDENTE') < :maximo
                        ON CONFLICT (recurso, id_externo) WHERE status IN ('PENDENTE', 'PROCESSANDO') DO NOTHING
                        """)
                .param("r", recurso).param("id", idExterno).param("maximo", maximoPendentes).update();
        return inseridos == 1 ? Solicitacao.ENFILEIRADO : Solicitacao.FILA_CHEIA;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<Pedido> reservar(int limite) {
        return jdbc.sql("""
                        UPDATE controle.fila_sob_demanda f SET status = 'PROCESSANDO', tentativas = f.tentativas + 1
                         WHERE f.id IN (SELECT id FROM controle.fila_sob_demanda WHERE status = 'PENDENTE'
                                         ORDER BY solicitado_em LIMIT :limite FOR UPDATE SKIP LOCKED)
                        RETURNING f.id, f.recurso, f.id_externo, f.tentativas
                        """)
                .param("limite", limite)
                .query((rs, i) -> new Pedido(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4)))
                .list();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void concluir(long pedidoId, int cargaId) {
        jdbc.sql("""
                UPDATE controle.fila_sob_demanda SET status = 'CONCLUIDO', processado_em = now(), carga_id = :carga
                 WHERE id = :id
                """).param("id", pedidoId).param("carga", cargaId).update();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void falhar(long pedidoId, String erro) {
        jdbc.sql("""
                UPDATE controle.fila_sob_demanda SET status = 'FALHOU', processado_em = now(), erro = :erro
                 WHERE id = :id
                """)
                .param("id", pedidoId)
                .param("erro", erro == null ? null : erro.substring(0, Math.min(erro.length(), TAMANHO_MAXIMO_ERRO)))
                .update();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int apagarResolvidos(int dias) {
        return jdbc.sql("""
                DELETE FROM controle.fila_sob_demanda
                 WHERE status IN ('CONCLUIDO', 'FALHOU') AND processado_em < now() - make_interval(days => :dias)
                """).param("dias", dias).update();
    }
}
