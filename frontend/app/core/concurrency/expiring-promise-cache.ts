/**
 * Promise cache with expiry and single flight. The promise is stored as soon as the work starts, so concurrent
 * callers with the same key share one execution instead of each starting its own (the thundering herd when a
 * popular entry expires). A rejected promise is evicted so the next caller tries again.
 *
 * Bounded by `maxEntries`: keys may come from URL ids (preview images, feeds, embedded charts), and without a bound
 * the map would grow with every new id. Above it, expired entries go first, then the least recently stored.
 *
 * @module ~/core/concurrency/expiring-promise-cache
 * @layer core
 */

type Entry<V> = { expiresAt: number; value: Promise<V> };

/**
 * Promise cache with per-entry expiry, single flight and a size bound.
 *
 * @typeParam V - Value the cached promises resolve to.
 */
export class ExpiringPromiseCache<V> {
  readonly #entries = new Map<string, Entry<V>>();

  constructor(
    readonly maxEntries: number,
    private readonly now: () => number = Date.now,
  ) {
    if (!Number.isInteger(maxEntries) || maxEntries < 1) throw new RangeError(`Invalid cache size: ${maxEntries}`);
  }

  get size(): number {
    return this.#entries.size;
  }

  /** The stored promise for the key while fresh; otherwise starts `create` and stores its promise for `ttlMs`. */
  getOrCreate(key: string, ttlMs: number, create: () => Promise<V>): Promise<V> {
    const now = this.now();
    const current = this.#entries.get(key);
    if (current && current.expiresAt > now) return current.value;

    const value = new Promise<V>((resolve) => resolve(create()));
    // Reinserted at the end: Map order is insertion order, and eviction starts from the front.
    this.#entries.delete(key);
    this.#entries.set(key, { expiresAt: now + ttlMs, value });
    if (this.#entries.size > this.maxEntries) this.#evict(now);
    // Removes only its own entry: a late failure must not delete the call that already replaced it.
    value.catch(() => {
      if (this.#entries.get(key)?.value === value) this.#entries.delete(key);
    });
    return value;
  }

  #evict(now: number) {
    for (const [key, entry] of this.#entries) if (entry.expiresAt <= now) this.#entries.delete(key);
    for (const key of this.#entries.keys()) {
      if (this.#entries.size <= this.maxEntries) break;
      this.#entries.delete(key);
    }
  }
}
