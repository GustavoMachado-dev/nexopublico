/**
 * Counting semaphore for asynchronous work (Dijkstra's P/V over promises). Node runs JavaScript on one thread, so
 * there are no data races, but there is concurrency: while one call awaits the network, others start. A semaphore
 * bounds how many run at once (bulkhead), so a burst of visitors cannot open an unbounded number of calls to the
 * backend, whose own connection pool and slots for heavy queries are small.
 *
 * Fair (FIFO): a released permit is handed straight to the oldest waiter, and tryAcquire does not jump the queue, so
 * no caller starves. Waiting is bounded three ways: the queue length (maxQueue), a timeout and an AbortSignal.
 *
 * @module ~/core/concurrency/semaphore
 * @layer core
 */

/** Gives the permit back. Calling it more than once has no effect. */
export type Release = () => void;

/** Limits on how long `acquire` may wait for a permit. */
export interface AcquireOptions {
  /** Gives up waiting when aborted (the visitor left the page); rejects with the signal's reason. */
  signal?: AbortSignal;
  /** Gives up waiting after this many milliseconds; rejects with SemaphoreTimeoutError. */
  timeoutMs?: number;
}

/** No permit became free within the timeout. */
export class SemaphoreTimeoutError extends Error {
  constructor(readonly timeoutMs: number) {
    super(`No permit became free within ${timeoutMs} ms`);
    this.name = "SemaphoreTimeoutError";
  }
}

/** The waiting queue is full: the caller is rejected at once instead of waiting (backpressure). */
export class SemaphoreSaturatedError extends Error {
  constructor(readonly maxQueue: number) {
    super(`The semaphore queue is full (${maxQueue} waiting)`);
    this.name = "SemaphoreSaturatedError";
  }
}

type Waiter = { grant: (release: Release) => void };

/**
 * Fair counting semaphore over promises: at most `capacity` holders, waiters served in arrival order.
 *
 * @concurrency Every operation is synchronous JavaScript, so it is atomic on the event loop without locks.
 */
export class Semaphore {
  #available: number;
  readonly #waiters: Waiter[] = [];

  /**
   * @param capacity - How many permits exist: the maximum number of holders at the same time.
   * @param maxQueue - How many callers may wait; beyond it, acquire rejects with SemaphoreSaturatedError.
   */
  constructor(
    readonly capacity: number,
    readonly maxQueue = Number.POSITIVE_INFINITY,
  ) {
    if (!Number.isInteger(capacity) || capacity < 1) throw new RangeError(`Invalid semaphore capacity: ${capacity}`);
    if (!(maxQueue >= 0)) throw new RangeError(`Invalid semaphore queue limit: ${maxQueue}`);
    this.#available = capacity;
  }

  /** Permits free right now. */
  get available(): number {
    return this.#available;
  }

  /** Callers waiting for a permit. */
  get waiting(): number {
    return this.#waiters.length;
  }

  /** Takes a permit only if one is free and nobody is waiting for it; otherwise null, without waiting. */
  tryAcquire(): Release | null {
    if (this.#available === 0 || this.#waiters.length > 0) return null;
    this.#available--;
    return this.#releaser();
  }

  /** Waits for a permit (P). Resolves with the function that gives it back (V). */
  acquire({ signal, timeoutMs }: AcquireOptions = {}): Promise<Release> {
    if (signal?.aborted) return Promise.reject(signal.reason);
    const immediate = this.tryAcquire();
    if (immediate) return Promise.resolve(immediate);
    if (this.#waiters.length >= this.maxQueue) return Promise.reject(new SemaphoreSaturatedError(this.maxQueue));

    return new Promise<Release>((resolve, reject) => {
      let timer: ReturnType<typeof setTimeout> | undefined;
      const cleanup = () => {
        clearTimeout(timer);
        signal?.removeEventListener("abort", onAbort);
      };
      const leave = (reason: unknown) => {
        const index = this.#waiters.indexOf(waiter);
        if (index >= 0) this.#waiters.splice(index, 1);
        cleanup();
        reject(reason);
      };
      const onAbort = () => leave(signal!.reason);
      const waiter: Waiter = {
        grant: (release) => {
          cleanup();
          resolve(release);
        },
      };

      if (timeoutMs != null) timer = setTimeout(() => leave(new SemaphoreTimeoutError(timeoutMs)), timeoutMs);
      signal?.addEventListener("abort", onAbort, { once: true });
      this.#waiters.push(waiter);
    });
  }

  /** Runs the task holding a permit and gives it back when the task settles, even if it fails. */
  async run<T>(task: () => Promise<T> | T, options?: AcquireOptions): Promise<T> {
    const release = await this.acquire(options);
    try {
      return await task();
    } finally {
      release();
    }
  }

  #releaser(): Release {
    let released = false;
    return () => {
      if (released) return;
      released = true;
      // Hand-off: the permit goes straight to the oldest waiter, never back to the pool while someone waits.
      const next = this.#waiters.shift();
      if (next) next.grant(this.#releaser());
      else this.#available++;
    };
  }
}
