package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Limite de consultas pesadas (análises) rodando ao mesmo tempo. Sem ele, poucas requisições com parâmetros
 * diferentes, sem acerto de cache, ocupariam todas as conexões do pool por até 30 s, e o resto do site ficaria
 * sem banco.
 *
 * A vaga é obtida antes de a transação abrir: quem espera não segura conexão. Sem vaga dentro de
 * {@code waitTime}, a resposta é 503 (ServiceBusyException). Quem chama fica em cache (@Cacheable), então só
 * os cálculos novos passam por aqui; as respostas já calculadas não esperam vaga nem usam o banco.
 *
 * Reentrante: uma consulta pesada que chama outra (lançamentos incomuns → laboratório → valores do ano) usa a
 * vaga que já tem. Pedir uma segunda vaga travaria quando todas estivessem com consultas desse tipo.
 */
@Component
public class HeavyQueries {

    private final Semaphore slots;
    private final long waitMillis;
    private final TransactionTemplate tx;
    private final ThreadLocal<Boolean> withSlot = ThreadLocal.withInitial(() -> false);

    public HeavyQueries(@Value("${nexopublico.pesadas.simultaneas:2}") int concurrent,
                            @Value("${nexopublico.pesadas.espera:2s}") Duration waitTime,
                            PlatformTransactionManager transactions) {
        this.slots = new Semaphore(concurrent, true);
        this.waitMillis = waitTime.toMillis();
        this.tx = new TransactionTemplate(transactions);
        this.tx.setReadOnly(true);
        this.tx.setTimeout(30);
    }

    public <T> T execute(Supplier<T> query) {
        if (withSlot.get()) return query.get();
        try {
            if (!slots.tryAcquire(waitMillis, TimeUnit.MILLISECONDS)) throw new ServiceBusyException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceBusyException();
        }
        withSlot.set(true);
        try {
            return tx.execute(status -> query.get());
        } finally {
            withSlot.remove();
            slots.release();
        }
    }

    /**
     * Para análises com cálculo de CPU pesado: só a {@code reading} do banco roda na transação (a conexão volta ao
     * pool assim que ela termina); o {@code calculation} roda depois, fora da transação, ainda sob a vaga — assim uma
     * análise não segura uma conexão ociosa durante o processamento. Reentrante como {@link #execute(Supplier)}:
     * chamada de dentro de outra consulta pesada reaproveita a vaga e a transação já abertas.
     */
    public <D, R> R execute(Supplier<D> reading, Function<D, R> calculation) {
        if (withSlot.get()) return calculation.apply(reading.get());
        try {
            if (!slots.tryAcquire(waitMillis, TimeUnit.MILLISECONDS)) throw new ServiceBusyException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceBusyException();
        }
        withSlot.set(true);
        try {
            D dados = tx.execute(status -> reading.get());
            return calculation.apply(dados);
        } finally {
            withSlot.remove();
            slots.release();
        }
    }

    /** Vagas livres agora (para testes e diagnóstico). */
    int free() {
        return slots.availablePermits();
    }
}
