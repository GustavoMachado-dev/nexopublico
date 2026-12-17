import { describe, expect, it, vi } from "vitest";
import { ExpiringPromiseCache } from "~/core/concurrency/expiring-promise-cache";

describe("ExpiringPromiseCache", () => {
  it("shares one execution between concurrent callers (single flight)", async () => {
    const cache = new ExpiringPromiseCache<number>(10);
    const create = vi.fn(async () => 42);
    const results = await Promise.all([1, 2, 3].map(() => cache.getOrCreate("k", 1000, create)));
    expect(results).toEqual([42, 42, 42]);
    expect(create).toHaveBeenCalledTimes(1);
  });

  it("creates again after the entry expires", async () => {
    let now = 0;
    const cache = new ExpiringPromiseCache<number>(10, () => now);
    const create = vi.fn(async () => now);
    await cache.getOrCreate("k", 1000, create);
    now = 999;
    await cache.getOrCreate("k", 1000, create);
    now = 1000;
    await cache.getOrCreate("k", 1000, create);
    expect(create).toHaveBeenCalledTimes(2);
  });

  it("evicts a failure so the next caller tries again", async () => {
    const cache = new ExpiringPromiseCache<number>(10);
    await expect(cache.getOrCreate("k", 1000, () => Promise.reject(new Error("down")))).rejects.toThrow("down");
    await Promise.resolve();
    expect(await cache.getOrCreate("k", 1000, async () => 1)).toBe(1);
  });

  it("turns a synchronous throw into a rejection", async () => {
    const cache = new ExpiringPromiseCache<number>(10);
    await expect(
      cache.getOrCreate("k", 1000, () => {
        throw new Error("sync");
      }),
    ).rejects.toThrow("sync");
  });

  it("stays within maxEntries, dropping the oldest first", async () => {
    const cache = new ExpiringPromiseCache<string>(2);
    for (const key of ["a", "b", "c"]) await cache.getOrCreate(key, 1000, async () => key);
    expect(cache.size).toBe(2);
    const create = vi.fn(async () => "a2");
    await cache.getOrCreate("a", 1000, create);
    expect(create).toHaveBeenCalledTimes(1);
  });
});
