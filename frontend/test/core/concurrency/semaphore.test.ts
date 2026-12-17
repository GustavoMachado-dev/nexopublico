import { describe, expect, it, vi } from "vitest";
import { Semaphore, SemaphoreSaturatedError, SemaphoreTimeoutError } from "~/core/concurrency/semaphore";

const tick = () => new Promise((resolve) => setTimeout(resolve, 0));

describe("Semaphore", () => {
  it("never lets more than `capacity` tasks run at the same time", async () => {
    const semaphore = new Semaphore(2);
    let running = 0;
    let peak = 0;
    const task = async () => {
      running++;
      peak = Math.max(peak, running);
      await tick();
      running--;
    };
    await Promise.all(Array.from({ length: 8 }, () => semaphore.run(task)));
    expect(peak).toBe(2);
    expect(semaphore.available).toBe(2);
  });

  it("hands permits to waiters in arrival order (FIFO)", async () => {
    const semaphore = new Semaphore(1);
    const release = await semaphore.acquire();
    const order: number[] = [];
    const waiters = [1, 2, 3].map((n) => semaphore.acquire().then((r) => (order.push(n), r())));
    release();
    await Promise.all(waiters);
    expect(order).toEqual([1, 2, 3]);
  });

  it("tryAcquire does not jump the queue", async () => {
    const semaphore = new Semaphore(1);
    const release = await semaphore.acquire();
    const waiting = semaphore.acquire();
    // the permit goes to the waiter, not back to the pool
    release();
    expect(semaphore.tryAcquire()).toBeNull();
    (await waiting)();
    expect(semaphore.tryAcquire()).not.toBeNull();
  });

  it("gives up after the timeout and leaves the queue", async () => {
    vi.useFakeTimers();
    try {
      const semaphore = new Semaphore(1);
      await semaphore.acquire();
      const waiting = semaphore.acquire({ timeoutMs: 100 });
      vi.advanceTimersByTime(100);
      await expect(waiting).rejects.toBeInstanceOf(SemaphoreTimeoutError);
      expect(semaphore.waiting).toBe(0);
    } finally {
      vi.useRealTimers();
    }
  });

  it("gives up when the signal aborts, with the signal's reason", async () => {
    const semaphore = new Semaphore(1);
    await semaphore.acquire();
    const controller = new AbortController();
    const waiting = semaphore.acquire({ signal: controller.signal });
    controller.abort(new Error("visitor left"));
    await expect(waiting).rejects.toThrow("visitor left");
    expect(semaphore.waiting).toBe(0);
  });

  it("rejects at once when the queue is full (backpressure)", async () => {
    const semaphore = new Semaphore(1, 1);
    await semaphore.acquire();
    void semaphore.acquire();
    await expect(semaphore.acquire()).rejects.toBeInstanceOf(SemaphoreSaturatedError);
  });

  it("ignores a second release and frees the permit when the task fails", async () => {
    const semaphore = new Semaphore(1);
    const release = await semaphore.acquire();
    release();
    release();
    expect(semaphore.available).toBe(1);
    await expect(semaphore.run(() => Promise.reject(new Error("boom")))).rejects.toThrow("boom");
    expect(semaphore.available).toBe(1);
  });

  it("refuses an invalid capacity", () => {
    expect(() => new Semaphore(0)).toThrow(RangeError);
  });
});
