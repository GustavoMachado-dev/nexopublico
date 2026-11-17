package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import com.fasterxml.jackson.annotation.JsonValue;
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
 * Data load queue of the admin panel. The admin enqueues several (reference data, years, expenses, summaries) and they
 * run <b>one at a time</b>, in the background, on a single thread — respecting the lock of
 * {@link SynchronizationService}. Each task tracks its <b>live steps</b> (each Chamber resource),
 * reported by the data load pipeline.
 *
 * State in memory only: queued, running and a short history. It is lost on a restart (the definitive history
 * lives in {@code controle.carga}).
 */
@Service
public class DataLoadQueue {

    public enum Kind implements CodedEnum {
        REFERENCE_DATA("CADASTROS"), YEAR("ANO"), PROPOSALS("PROPOSICOES"), EVENTS("EVENTOS"), VOTING_EVENTS("VOTACOES"), EXPENSES("DESPESAS"), SUMMARIES("RESUMOS");

        private final String code;

        Kind(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Kind fromCode(String code) { return CodedEnum.fromCode(Kind.class, code); }
    }

    public enum Situation implements CodedEnum {
        PENDING("PENDENTE"), RUNNING("EXECUTANDO"), COMPLETED("CONCLUIDA"), FAILED("FALHOU"), CANCELLED("CANCELADA");

        private final String code;

        Situation(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Situation fromCode(String code) { return CodedEnum.fromCode(Situation.class, code); }
    }

    private static final int MAX_HISTORY = 30;

    private final SynchronizationService synchronization;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "fila-cargas");
        t.setDaemon(true);
        return t;
    });
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicBoolean draining = new AtomicBoolean(false);

    /** Queue, running task and history. Accessed under this instance's lock (the public methods are synchronized). */
    private final Deque<Task> pendingCount = new ArrayDeque<>();
    private final Deque<Task> history = new ArrayDeque<>();
    private volatile Task running;

    public DataLoadQueue(SynchronizationService synchronization) {
        this.synchronization = synchronization;
    }

    /** Queue task. Mutable during execution (situation, steps, times); read as a snapshot by {@link #photo()}. */
    public static final class Task {
        private final long id;
        private final Kind kind;
        private final int value;      // legislative term (CADASTROS) or year (the others)
        private final boolean force;
        private final Instant queuedAt;
        private volatile Situation situation = Situation.PENDING;
        private volatile Instant startedAt;
        private volatile Instant completedAt;
        private volatile String error;
        private final List<DataLoadResultDTO> steps = new ArrayList<>(); // guarded by the queue's lock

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
        /** Steps completed so far (immutable snapshot). */
        public List<DataLoadResultDTO> steps() { return List.copyOf(steps); }
    }

    /** Snapshot of the queue for the response. */
    public record State(Task running, List<Task> pendingCount, List<Task> completedCount) {}

    /** Enqueues a data load and starts draining the queue if it is idle. */
    public synchronized State enqueue(Kind kind, int value, boolean force) {
        if (value <= 0) throw new IllegalArgumentException("valor inválido: " + value);
        pendingCount.addLast(new Task(sequence.incrementAndGet(), kind, value, force));
        if (draining.compareAndSet(false, true)) executor.submit(this::drain);
        return photo();
    }

    /** Cancels a task that is still pending (not the one running). */
    public synchronized State cancel(long id) {
        pendingCount.removeIf(t -> {
            if (t.id == id) { t.situation = Situation.CANCELLED; t.completedAt = Instant.now(); return true; }
            return false;
        });
        return photo();
    }

    /** Clears the history of finished tasks (does not affect the queue or the running task). */
    public synchronized State clearHistory() {
        history.clear();
        return photo();
    }

    public synchronized State state() {
        return photo();
    }

    /** Is anything running or waiting? */
    public synchronized boolean active() {
        return running != null || !pendingCount.isEmpty();
    }

    // --- Execution ---

    private void drain() {
        try {
            Task task;
            while ((task = nextTask()) != null) {
                executeTask(task);
            }
        } finally {
            draining.set(false);
            // So that a task enqueued between nextTask()==null and draining=false is not left stranded.
            synchronized (this) {
                if (!pendingCount.isEmpty() && draining.compareAndSet(false, true)) executor.submit(this::drain);
            }
        }
    }

    private synchronized Task nextTask() {
        Task t = pendingCount.pollFirst();
        if (t != null) {
            t.situation = Situation.RUNNING;
            t.startedAt = Instant.now();
            running = t;
        }
        return t;
    }

    private void executeTask(Task t) {
        try {
            // Progress is called on the data load thread; stores the step under the queue's lock so the snapshot
            // stays consistent.
            java.util.function.Consumer<DataLoadResultDTO> progress = r -> {
                synchronized (this) { t.steps.add(r); }
            };
            switch (t.kind) {
                case REFERENCE_DATA -> synchronization.loadRegistries(t.value, t.force, progress);
                case YEAR -> synchronization.loadYear(t.value, t.force, progress);
                case PROPOSALS -> synchronization.loadProposals(t.value, t.force, progress);
                case EVENTS -> synchronization.loadEvents(t.value, t.force, progress);
                case VOTING_EVENTS -> synchronization.loadVotingEvents(t.value, t.force, progress);
                case EXPENSES -> progress.accept(synchronization.loadExpenses(t.value));
                case SUMMARIES -> progress.accept(synchronization.recalculateSummaries(t.value));
            }
            boolean failed;
            synchronized (this) {
                failed = t.steps.stream().anyMatch(r ->
                        r.situation() == DataLoadResultDTO.Situation.FAILED || r.situation() == DataLoadResultDTO.Situation.REJECTED);
            }
            t.situation = failed ? Situation.FAILED : Situation.COMPLETED;
        } catch (RuntimeException e) {
            t.situation = Situation.FAILED;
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
            case REFERENCE_DATA -> "Cadastros · legislatura " + value;
            case YEAR -> "Ano " + value;
            case PROPOSALS -> "Proposições " + value;
            case EVENTS -> "Eventos " + value;
            case VOTING_EVENTS -> "Votações " + value;
            case EXPENSES -> "Despesas " + value;
            case SUMMARIES -> "Resumos " + value;
        };
        return force ? base + " (forçado)" : base;
    }

    public static Optional<Kind> kind(String name) {
        try {
            return Optional.of(Kind.fromCode(name.toUpperCase()));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
