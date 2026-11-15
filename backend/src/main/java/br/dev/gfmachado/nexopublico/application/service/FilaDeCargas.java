package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Fila de cargas do painel de administração. O admin enfileira várias (cadastros, anos, despesas, resumos) e elas
 * rodam <b>uma de cada vez</b>, em segundo plano, numa thread única — respeitando a trava do
 * {@link SincronizacaoService}. Cada tarefa acompanha as suas <b>etapas ao vivo</b> (cada recurso da Câmara),
 * reportadas pelo pipeline de carga.
 *
 * Estado só em memória: enfileirar, executando e um histórico curto. Some num reinício (o histórico definitivo
 * fica em controle.carga).
 */
@Service
public class FilaDeCargas {

    public enum Tipo { CADASTROS, ANO, PROPOSICOES, EVENTOS, VOTACOES, DESPESAS, RESUMOS }

    public enum Situacao { PENDENTE, EXECUTANDO, CONCLUIDA, FALHOU, CANCELADA }

    private static final int MAX_HISTORICO = 30;

    private final SincronizacaoService sincronizacao;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(tarefa -> {
        Thread t = new Thread(tarefa, "fila-cargas");
        t.setDaemon(true);
        return t;
    });
    private final AtomicLong sequencia = new AtomicLong();
    private final AtomicBoolean drenando = new AtomicBoolean(false);

    /** Fila, tarefa em execução e histórico. Acesso sob o lock desta instância (os métodos públicos são synchronized). */
    private final Deque<Tarefa> pendentes = new ArrayDeque<>();
    private final Deque<Tarefa> historico = new ArrayDeque<>();
    private volatile Tarefa executando;

    public FilaDeCargas(SincronizacaoService sincronizacao) {
        this.sincronizacao = sincronizacao;
    }

    /** Tarefa da fila. Mutável durante a execução (situação, etapas, tempos); lida como foto por {@link #foto()}. */
    public static final class Tarefa {
        private final long id;
        private final Tipo tipo;
        private final int valor;      // legislatura (CADASTROS) ou ano (demais)
        private final boolean forcar;
        private final Instant enfileiradaEm;
        private volatile Situacao situacao = Situacao.PENDENTE;
        private volatile Instant iniciadaEm;
        private volatile Instant concluidaEm;
        private volatile String erro;
        private final List<ResultadoCargaDTO> etapas = new ArrayList<>(); // guardado sob o lock da fila

        Tarefa(long id, Tipo tipo, int valor, boolean forcar) {
            this.id = id;
            this.tipo = tipo;
            this.valor = valor;
            this.forcar = forcar;
            this.enfileiradaEm = Instant.now();
        }

        public long id() { return id; }
        public Tipo tipo() { return tipo; }
        public int valor() { return valor; }
        public boolean forcar() { return forcar; }
        public Situacao situacao() { return situacao; }
        public Instant enfileiradaEm() { return enfileiradaEm; }
        public Instant iniciadaEm() { return iniciadaEm; }
        public Instant concluidaEm() { return concluidaEm; }
        public String erro() { return erro; }
        public String descricao() { return descricaoDe(tipo, valor, forcar); }
        /** Etapas concluídas até agora (foto imutável). */
        public List<ResultadoCargaDTO> etapas() { return List.copyOf(etapas); }
    }

    /** Foto da fila para a resposta. */
    public record Estado(Tarefa executando, List<Tarefa> pendentes, List<Tarefa> concluidas) {}

    /** Enfileira uma carga e começa a drenar a fila se estiver parada. */
    public synchronized Estado enfileirar(Tipo tipo, int valor, boolean forcar) {
        if (valor <= 0) throw new IllegalArgumentException("valor inválido: " + valor);
        pendentes.addLast(new Tarefa(sequencia.incrementAndGet(), tipo, valor, forcar));
        if (drenando.compareAndSet(false, true)) executor.submit(this::drenar);
        return foto();
    }

    /** Cancela uma tarefa ainda pendente (não a que está executando). */
    public synchronized Estado cancelar(long id) {
        pendentes.removeIf(t -> {
            if (t.id == id) { t.situacao = Situacao.CANCELADA; t.concluidaEm = Instant.now(); return true; }
            return false;
        });
        return foto();
    }

    /** Limpa o histórico das tarefas já terminadas (não afeta a fila nem a execução). */
    public synchronized Estado limparHistorico() {
        historico.clear();
        return foto();
    }

    public synchronized Estado estado() {
        return foto();
    }

    /** Há algo rodando ou esperando? */
    public synchronized boolean ativa() {
        return executando != null || !pendentes.isEmpty();
    }

    // --- Execução ---

    private void drenar() {
        try {
            Tarefa tarefa;
            while ((tarefa = proxima()) != null) {
                executarTarefa(tarefa);
            }
        } finally {
            drenando.set(false);
            // Uma tarefa enfileirada entre o proxima()==null e o drenando=false não ficaria parada.
            synchronized (this) {
                if (!pendentes.isEmpty() && drenando.compareAndSet(false, true)) executor.submit(this::drenar);
            }
        }
    }

    private synchronized Tarefa proxima() {
        Tarefa t = pendentes.pollFirst();
        if (t != null) {
            t.situacao = Situacao.EXECUTANDO;
            t.iniciadaEm = Instant.now();
            executando = t;
        }
        return t;
    }

    private void executarTarefa(Tarefa t) {
        try {
            // O progresso é chamado na thread da carga; guarda a etapa sob o lock da fila para a foto ficar consistente.
            java.util.function.Consumer<ResultadoCargaDTO> progresso = r -> {
                synchronized (this) { t.etapas.add(r); }
            };
            switch (t.tipo) {
                case CADASTROS -> sincronizacao.carregarCadastros(t.valor, t.forcar, progresso);
                case ANO -> sincronizacao.carregarAno(t.valor, t.forcar, progresso);
                case PROPOSICOES -> sincronizacao.carregarProposicoes(t.valor, t.forcar, progresso);
                case EVENTOS -> sincronizacao.carregarEventos(t.valor, t.forcar, progresso);
                case VOTACOES -> sincronizacao.carregarVotacoes(t.valor, t.forcar, progresso);
                case DESPESAS -> progresso.accept(sincronizacao.carregarDespesas(t.valor));
                case RESUMOS -> progresso.accept(sincronizacao.recalcularResumos(t.valor));
            }
            boolean falhou;
            synchronized (this) {
                falhou = t.etapas.stream().anyMatch(r ->
                        r.situacao() == ResultadoCargaDTO.Situacao.FALHOU || r.situacao() == ResultadoCargaDTO.Situacao.RECUSADA);
            }
            t.situacao = falhou ? Situacao.FALHOU : Situacao.CONCLUIDA;
        } catch (RuntimeException e) {
            t.situacao = Situacao.FALHOU;
            t.erro = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        } finally {
            t.concluidaEm = Instant.now();
            synchronized (this) {
                executando = null;
                historico.addFirst(t);
                while (historico.size() > MAX_HISTORICO) historico.removeLast();
            }
        }
    }

    private Estado foto() {
        return new Estado(executando, List.copyOf(pendentes), List.copyOf(historico));
    }

    public static String descricaoDe(Tipo tipo, int valor, boolean forcar) {
        String base = switch (tipo) {
            case CADASTROS -> "Cadastros · legislatura " + valor;
            case ANO -> "Ano " + valor;
            case PROPOSICOES -> "Proposições " + valor;
            case EVENTOS -> "Eventos " + valor;
            case VOTACOES -> "Votações " + valor;
            case DESPESAS -> "Despesas " + valor;
            case RESUMOS -> "Resumos " + valor;
        };
        return forcar ? base + " (forçado)" : base;
    }

    public static Optional<Tipo> tipo(String nome) {
        try {
            return Optional.of(Tipo.valueOf(nome.toUpperCase()));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
