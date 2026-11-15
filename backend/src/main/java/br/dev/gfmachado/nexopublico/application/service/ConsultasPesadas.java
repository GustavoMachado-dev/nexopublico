package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.exception.ServicoOcupadoException;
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
 * {@code espera}, a resposta é 503 (ServicoOcupadoException). Quem chama fica em cache (@Cacheable), então só
 * os cálculos novos passam por aqui; as respostas já calculadas não esperam vaga nem usam o banco.
 *
 * Reentrante: uma consulta pesada que chama outra (lançamentos incomuns → laboratório → valores do ano) usa a
 * vaga que já tem. Pedir uma segunda vaga travaria quando todas estivessem com consultas desse tipo.
 */
@Component
public class ConsultasPesadas {

    private final Semaphore vagas;
    private final long esperaMillis;
    private final TransactionTemplate transacao;
    private final ThreadLocal<Boolean> comVaga = ThreadLocal.withInitial(() -> false);

    public ConsultasPesadas(@Value("${nexopublico.pesadas.simultaneas:2}") int simultaneas,
                            @Value("${nexopublico.pesadas.espera:2s}") Duration espera,
                            PlatformTransactionManager transacoes) {
        this.vagas = new Semaphore(simultaneas, true);
        this.esperaMillis = espera.toMillis();
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setReadOnly(true);
        this.transacao.setTimeout(30);
    }

    public <T> T executar(Supplier<T> consulta) {
        if (comVaga.get()) return consulta.get();
        try {
            if (!vagas.tryAcquire(esperaMillis, TimeUnit.MILLISECONDS)) throw new ServicoOcupadoException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicoOcupadoException();
        }
        comVaga.set(true);
        try {
            return transacao.execute(status -> consulta.get());
        } finally {
            comVaga.remove();
            vagas.release();
        }
    }

    /**
     * Para análises com cálculo de CPU pesado: só a {@code leitura} do banco roda na transação (a conexão volta ao
     * pool assim que ela termina); o {@code calculo} roda depois, fora da transação, ainda sob a vaga — assim uma
     * análise não segura uma conexão ociosa durante o processamento. Reentrante como {@link #executar(Supplier)}:
     * chamada de dentro de outra consulta pesada reaproveita a vaga e a transação já abertas.
     */
    public <D, R> R executar(Supplier<D> leitura, Function<D, R> calculo) {
        if (comVaga.get()) return calculo.apply(leitura.get());
        try {
            if (!vagas.tryAcquire(esperaMillis, TimeUnit.MILLISECONDS)) throw new ServicoOcupadoException();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicoOcupadoException();
        }
        comVaga.set(true);
        try {
            D dados = transacao.execute(status -> leitura.get());
            return calculo.apply(dados);
        } finally {
            comVaga.remove();
            vagas.release();
        }
    }

    /** Vagas livres agora (para testes e diagnóstico). */
    int livres() {
        return vagas.availablePermits();
    }
}
