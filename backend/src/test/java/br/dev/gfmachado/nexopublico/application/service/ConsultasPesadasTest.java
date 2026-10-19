package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.exception.ServicoOcupadoException;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConsultasPesadasTest {

    /** Transação vazia: aqui só importa a contagem de vagas. */
    static class SemBanco extends AbstractPlatformTransactionManager {
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
        @Override protected void doCommit(DefaultTransactionStatus status) {}
        @Override protected void doRollback(DefaultTransactionStatus status) {}
    }

    private final ConsultasPesadas pesadas = new ConsultasPesadas(1, Duration.ofMillis(50), new SemBanco());

    @Test
    void semVagaDa503DepoisDaEspera() throws Exception {
        CountDownLatch comVaga = new CountDownLatch(1);
        CountDownLatch liberar = new CountDownLatch(1);
        ExecutorService outra = Executors.newSingleThreadExecutor();
        try {
            Future<String> ocupante = outra.submit(() -> pesadas.executar(() -> {
                comVaga.countDown();
                await(liberar);
                return "ok";
            }));
            comVaga.await();

            assertThatThrownBy(() -> pesadas.executar(() -> "segunda")).isInstanceOf(ServicoOcupadoException.class);

            liberar.countDown();
            assertThat(ocupante.get()).isEqualTo("ok");
            assertThat(pesadas.executar(() -> "depois")).isEqualTo("depois");
        } finally {
            outra.shutdownNow();
        }
    }

    @Test
    void consultaDentroDeOutraUsaAMesmaVaga() {
        String resultado = pesadas.executar(() -> pesadas.executar(() -> "aninhada"));
        assertThat(resultado).isEqualTo("aninhada");
        assertThat(pesadas.livres()).isEqualTo(1);
    }

    @Test
    void erroDevolveAVaga() {
        assertThatThrownBy(() -> pesadas.executar(() -> { throw new IllegalStateException("falhou"); }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(pesadas.livres()).isEqualTo(1);
        assertThat(pesadas.executar(() -> "de novo")).isEqualTo("de novo");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
