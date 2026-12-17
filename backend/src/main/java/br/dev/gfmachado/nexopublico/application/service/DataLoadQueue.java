package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import com.fasterxml.jackson.annotation.JsonValue;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Data load queue of the admin panel. The admin enqueues several (reference data, years,
 * expenses, summaries) and they run <b>one at a time</b>, in the background, on a single thread —
 * respecting the lock of {@link SynchronizationService}. Each task tracks its <b>live steps</b>
 * (each Chamber resource), reported by the data load pipeline.
 *
 * State in memory only: queued, running and a short history. It is lost on a restart (the
 * definitive history lives in {@code controle.carga}).
 *
 * Thread safety: the queue, the running task and the history are accessed under this instance's
 * lock (the public methods are synchronized).
 */
@Service
public class DataLoadQueue {

    /** Kind of data load a task runs. */
    public enum Kind implements CodedEnum {

        /** Reference data of a legislative term. */
        REFERENCE_DATA("CADASTROS"),

        /** All the files of a year, the expenses and the summaries. */
        YEAR("ANO"),

        /** Legislative proposal files of a year. */
        PROPOSALS("PROPOSICOES"),

        /** Event files of a year. */
        EVENTS("EVENTOS"),

        /** Voting event files of a year. */
        VOTING_EVENTS("VOTACOES"),

        /** Expenses of a year. */
        EXPENSES("DESPESAS"),

        /** Recalculation of a year's summaries. */
        SUMMARIES("RESUMOS");

        private final String code;

        /** Enum constant with its stored code. */
        Kind(String code) {
            this.code = code;
        }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue
        @Override
        public String code() {
            return code;
        }

        /** The code, as in {@link #code()}. */
        @Override
        public String toString() {
            return code;
        }

        /**
         * Constant with the given code.
         *
         * @throws IllegalArgumentException when no constant has the code
         */
        public static Kind fromCode(String code) {
            return CodedEnum.fromCode(Kind.class, code);
        }
    }

    /** Situation of a task. */
    public enum Situation implements CodedEnum {

        /** Waiting in the queue. */
        PENDING("PENDENTE"),

        /** Running now. */
        RUNNING("EXECUTANDO"),

        /** Finished with no failed or rejected step. */
        COMPLETED("CONCLUIDA"),

        /** Finished with a failed or rejected step, or stopped by an error. */
        FAILED("FALHOU"),

        /** Removed from the queue before running. */
        CANCELLED("CANCELADA");

        private final String code;

        /** Enum constant with its stored code. */
        Situation(String code) {
            this.code = code;
        }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue
        @Override
        public String code() {
            return code;
        }

        /** The code, as in {@link #code()}. */
        @Override
        public String toString() {
            return code;
        }

        /**
         * Constant with the given code.
         *
         * @throws IllegalArgumentException when no constant has the code
         */
        public static Situation fromCode(String code) {
            return CodedEnum.fromCode(Situation.class, code);
        }
    }

    /** Finished tasks kept in the history. */
    private static final int MAX_HISTORY = 30;

    private final SynchronizationService synchronization;

    /** Single daemon thread that runs the tasks one at a time. */
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "fila-cargas");
        t.setDaemon(true);
        return t;
    });

    /** Source of the task ids. */
    private final AtomicLong sequence = new AtomicLong();

    /** Whether a drain of the queue is submitted or running. */
    private final AtomicBoolean draining = new AtomicBoolean(false);

    /** Tasks waiting to run, in order. */
    private final Deque<Task> pendingCount = new ArrayDeque<>();

    /** Finished tasks, most recent first, up to {@value #MAX_HISTORY}. */
    private final Deque<Task> history = new ArrayDeque<>();

    /** Task running now; null when idle. */
    private volatile Task running;

    /** Uses the synchronization service to run each kind of data load. */
    public DataLoadQueue(SynchronizationService synchronization) {
        this.synchronization = synchronization;
    }

    /** Queue task. Mutable during execution (situation, steps, times); read as a snapshot by {@link #photo()}. */
    public static final class Task {

        private final long id;
        private final Kind kind;

        /** Legislative term (CADASTROS) or year (the others). */
        private final int value;

        private final boolean force;
        private final Instant queuedAt;
        private volatile Situation situation = Situation.PENDING;
        private volatile Instant startedAt;
        private volatile Instant completedAt;
        private volatile String error;

        /**
         * Written under the queue's lock by the data load thread; copy-on-write because the response
         * reads it through {@link #steps()} after the lock is released.
         */
        private final List<DataLoadResultDTO> steps = new CopyOnWriteArrayList<>();

        /** New pending task, queued now. */
        Task(long id, Kind kind, int value, boolean force) {
            this.id = id;
            this.kind = kind;
            this.value = value;
            this.force = force;
            this.queuedAt = Instant.now();
        }

        /** Id of the task, unique since the backend started. */
        public long id() {
            return id;
        }

        /** Kind of data load. */
        public Kind kind() {
            return kind;
        }

        /** Legislative term (CADASTROS) or year (the others). */
        public int value() {
            return value;
        }

        /** Whether files that did not change are loaded again. */
        public boolean force() {
            return force;
        }

        /** Current situation. */
        public Situation situation() {
            return situation;
        }

        /** When the task was queued. */
        public Instant queuedAt() {
            return queuedAt;
        }

        /** When the task started running; null while pending. */
        public Instant startedAt() {
            return startedAt;
        }

        /** When the task finished or was cancelled; null before that. */
        public Instant completedAt() {
            return completedAt;
        }

        /** Message of the error that stopped the task; null when there was none. */
        public String error() {
            return error;
        }

        /** Text that describes the task in the panel. */
        public String description() {
            return descriptionOf(kind, value, force);
        }

        /** Steps completed so far (immutable snapshot). */
        public List<DataLoadResultDTO> steps() {
            return List.copyOf(steps);
        }
    }

    /** Snapshot of the queue for the response. */
    public record State(
        Task running,
        List<Task> pendingCount,
        List<Task> completedCount
    ) {}

    /**
     * Enqueues a data load and starts draining the queue if it is idle.
     *
     * @param value legislative term (CADASTROS) or year (the others)
     * @throws IllegalArgumentException when the value is not positive
     */
    public synchronized State enqueue(Kind kind, int value, boolean force) {
        if (value <= 0) {
            throw new IllegalArgumentException("valor inválido: " + value);
        }

        pendingCount.addLast(
            new Task(
                sequence.incrementAndGet(),
                kind,
                value,
                force
            )
        );

        if (draining.compareAndSet(false, true)) {
            executor.submit(this::drain);
        }

        return photo();
    }

    /** Cancels a task that is still pending (not the one running). */
    public synchronized State cancel(long id) {
        pendingCount.removeIf(t -> {
            if (t.id == id) {
                t.situation = Situation.CANCELLED;
                t.completedAt = Instant.now();
                return true;
            }

            return false;
        });

        return photo();
    }

    /** Clears the history of finished tasks (does not affect the queue or the running task). */
    public synchronized State clearHistory() {
        history.clear();
        return photo();
    }

    /** Current snapshot of the queue. */
    public synchronized State state() {
        return photo();
    }

    /** Is anything running or waiting? */
    public synchronized boolean active() {
        return running != null || !pendingCount.isEmpty();
    }

    /** Runs the queued tasks until the queue is empty, then releases the drain. */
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
                if (!pendingCount.isEmpty() && draining.compareAndSet(false, true)) {
                    executor.submit(this::drain);
                }
            }
        }
    }

    /** Takes the next pending task and marks it as running; null when the queue is empty. */
    private synchronized Task nextTask() {
        Task t = pendingCount.pollFirst();

        if (t != null) {
            t.situation = Situation.RUNNING;
            t.startedAt = Instant.now();
            running = t;
        }

        return t;
    }

    /** Runs one task, recording its steps, its outcome and its place in the history. */
    private void executeTask(Task t) {
        try {
            // Progress is called on the data load thread; stores the step under the queue's lock so
            // the snapshot stays consistent.
            Consumer<DataLoadResultDTO> progress = r -> {
                synchronized (this) {
                    t.steps.add(r);
                }
            };

            switch (t.kind) {
                case REFERENCE_DATA -> synchronization.loadRegistries(t.value, t.force, progress);
                case YEAR -> synchronization.loadYear(t.value, t.force, progress);
                case PROPOSALS -> synchronization.loadProposals(t.value, t.force, progress);
                case EVENTS -> synchronization.loadEvents(t.value, t.force, progress);
                case VOTING_EVENTS -> synchronization.loadVotingEvents(t.value, t.force, progress);
                case EXPENSES -> progress.accept(synchronization.loadExpenses(t.value, t.force));
                case SUMMARIES -> progress.accept(synchronization.recalculateSummaries(t.value));
            }

            boolean failed;

            synchronized (this) {
                failed = (t.steps
                    .stream()
                    .anyMatch(
                        r -> r.situation() == DataLoadResultDTO.Situation.FAILED
                            || r.situation() == DataLoadResultDTO.Situation.REJECTED
                    )
                );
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

                while (history.size() > MAX_HISTORY) {
                    history.removeLast();
                }
            }
        }
    }

    /** Snapshot of the running task, the queue and the history; called under this instance's lock. */
    private State photo() {
        return new State(
            running,
            List.copyOf(pendingCount),
            List.copyOf(history)
        );
    }

    /** Text that describes a task in the panel, with "(forçado)" when it is forced. */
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

    /** Kind with the given code, ignoring case; empty when there is none. */
    public static Optional<Kind> kind(String name) {
        try {
            return Optional.of(Kind.fromCode(name.toUpperCase(Locale.ROOT)));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
