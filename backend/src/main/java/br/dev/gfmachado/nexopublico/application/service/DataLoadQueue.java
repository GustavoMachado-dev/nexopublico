package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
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
 * {@link SynchronizationService}. Cada tarefa acompanha as suas <b>etapas ao vivo</b> (cada recurso da Câmara),
 * reportadas pelo pipeline de carga.
 *
 * State só em memória: enfileirar, executando e um histórico curto. Some num reinício (o histórico definitivo
 * fica em controle.carga).
 */
@Service
public class DataLoadQueue {

    public enum Kind { CADASTROS, ANO, PROPOSICOES, EVENTOS, VOTACOES, DESPESAS, RESUMOS }

    public enum Situation { PENDENTE, EXECUTANDO, CONCLUIDA, FALHOU, CANCELADA }

    private static final int MAX_HISTORY = 30;

    private final SynchronizationService synchronization;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "fila-cargas");
        t.setDaemon(true);
        return t;
    });
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicBoolean draining = new AtomicBoolean(false);

    /** Fila, tarefa em execução e histórico. Access sob o lock desta instância (os métodos públicos são synchronized). */
    private final Deque<Task> pendingCount = new ArrayDeque<>();
    private final Deque<Task> history = new ArrayDeque<>();
    private volatile Task running;

    public DataLoadQueue(SynchronizationService synchronization) {
        this.synchronization = synchronization;
    }

    /** Task da fila. Mutável durante a execução (situação, etapas, tempos); lida como foto por {@link #photo()}. */
    public static final class Task {
        private final long id;
        private final Kind kind;
        private final int value;      // legislatura (CADASTROS) ou ano (demais)
        private final boolean force;
        private final Instant queuedAt;
        private volatile Situation situation = Situation.PENDENTE;
        private volatile Instant startedAt;
        private volatile Instant completedAt;
        private volatile String error;
        private final List<DataLoadResultDTO> steps = new ArrayList<>(); // guardado sob o lock da fila

        Task(long id, Kind kind, int value, boolean force) {
            this.id = id;
            this.kind = kind;
            this.value = value;
            this.force = force;
            this.queuedAt = Instant.now();
        }

        public long id() { return id; }
        public Kind kind() { return kind; }
        public int value() { return value; }
        public boolean force() { return force; }
        public Situation situation() { return situation; }
        public Instant queuedAt() { return queuedAt; }
        public Instant startedAt() { return startedAt; }
        public Instant completedAt() { return completedAt; }
        public String error() { return error; }
        public String description() { return descriptionOf(kind, value, force); }
        /** Etapas concluídas até agora (foto imutável). */
        public List<DataLoadResultDTO> steps() { return List.copyOf(steps); }
    }

    /** Foto da fila para a resposta. */
    public record State(Task running, List<Task> pendingCount, List<Task> completedCount) {}

    /** Enfileira uma carga e começa a drenar a fila se estiver parada. */
    public synchronized State enqueue(Kind kind, int value, boolean force) {
        if (value <= 0) throw new IllegalArgumentException("valor inválido: " + value);
        pendingCount.addLast(new Task(sequence.incrementAndGet(), kind, value, force));
        if (draining.compareAndSet(false, true)) executor.submit(this::drain);
        return photo();
    }

    /** Cancela uma tarefa ainda pendente (não a que está executando). */
    public synchronized State cancel(long id) {
        pendingCount.removeIf(t -> {
            if (t.id == id) { t.situation = Situation.CANCELADA; t.completedAt = Instant.now(); return true; }
            return false;
        });
        return photo();
    }

    /** Limpa o histórico das tarefas já terminadas (não afeta a fila nem a execução). */
    public synchronized State clearHistory() {
        history.clear();
        return photo();
    }

    public synchronized State state() {
        return photo();
    }

    /** Há algo rodando ou esperando? */
    public synchronized boolean active() {
        return running != null || !pendingCount.isEmpty();
    }

    // --- Execução ---

    private void drain() {
        try {
            Task task;
            while ((task = nextTask()) != null) {
                executeTask(task);
            }
        } finally {
            draining.set(false);
            // Uma tarefa enfileirada entre o proxima()==null e o drenando=false não ficaria parada.
            synchronized (this) {
                if (!pendingCount.isEmpty() && draining.compareAndSet(false, true)) executor.submit(this::drain);
            }
        }
    }

    private synchronized Task nextTask() {
        Task t = pendingCount.pollFirst();
        if (t != null) {
            t.situation = Situation.EXECUTANDO;
            t.startedAt = Instant.now();
            running = t;
        }
        return t;
    }

    private void executeTask(Task t) {
        try {
            // O progresso é chamado na thread da carga; guarda a etapa sob o lock da fila para a foto ficar consistente.
            java.util.function.Consumer<DataLoadResultDTO> progress = r -> {
                synchronized (this) { t.steps.add(r); }
            };
            switch (t.kind) {
                case CADASTROS -> synchronization.loadRegistries(t.value, t.force, progress);
                case ANO -> synchronization.loadYear(t.value, t.force, progress);
                case PROPOSICOES -> synchronization.loadProposals(t.value, t.force, progress);
                case EVENTOS -> synchronization.loadEvents(t.value, t.force, progress);
                case VOTACOES -> synchronization.loadVotingEvents(t.value, t.force, progress);
                case DESPESAS -> progress.accept(synchronization.loadExpenses(t.value));
                case RESUMOS -> progress.accept(synchronization.recalculateSummaries(t.value));
            }
            boolean failed;
            synchronized (this) {
                failed = t.steps.stream().anyMatch(r ->
                        r.situation() == DataLoadResultDTO.Situation.FALHOU || r.situation() == DataLoadResultDTO.Situation.RECUSADA);
            }
            t.situation = failed ? Situation.FALHOU : Situation.CONCLUIDA;
        } catch (RuntimeException e) {
            t.situation = Situation.FALHOU;
            t.error = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        } finally {
            t.completedAt = Instant.now();
            synchronized (this) {
                running = null;
                history.addFirst(t);
                while (history.size() > MAX_HISTORY) history.removeLast();
            }
        }
    }

    private State photo() {
        return new State(running, List.copyOf(pendingCount), List.copyOf(history));
    }

    public static String descriptionOf(Kind kind, int value, boolean force) {
        String base = switch (kind) {
            case CADASTROS -> "Cadastros · legislatura " + value;
            case ANO -> "Ano " + value;
            case PROPOSICOES -> "Proposições " + value;
            case EVENTOS -> "Eventos " + value;
            case VOTACOES -> "Votações " + value;
            case DESPESAS -> "Despesas " + value;
            case RESUMOS -> "Resumos " + value;
        };
        return force ? base + " (forçado)" : base;
    }

    public static Optional<Kind> kind(String name) {
        try {
            return Optional.of(Kind.valueOf(name.toUpperCase()));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
