/**
 * Process-wide singletons that survive module re-evaluation.
 *
 * An ES module is evaluated once per process, so a module-level `new X()` is already a singleton in production. In
 * development, Vite re-evaluates changed server modules (HMR) and a module-level instance is created again: a second
 * cache, a second semaphore with its own permits — and the concurrency limit silently doubles. The registry lives on
 * globalThis under a Symbol.for key, which every evaluation of every module resolves to the same object.
 *
 * Only the composition root (infra/container.server) and infrastructure state should call this: domain code receives
 * its dependencies, it does not look them up.
 *
 * @module ~/core/singleton
 * @layer core
 */

const REGISTRY = Symbol.for("nexopublico.singletons");

type Holder = { [REGISTRY]?: Map<string, unknown> };

function registry(): Map<string, unknown> {
  const holder = globalThis as Holder;
  return (holder[REGISTRY] ??= new Map());
}

/** The instance registered under `key`, created by `create` on the first call. */
export function singleton<T>(key: string, create: () => T): T {
  const instances = registry();
  if (!instances.has(key)) instances.set(key, create());
  return instances.get(key) as T;
}

/** Tests only: forgets every instance, so the next singleton() call creates a new one. */
export function resetSingletons(): void {
  registry().clear();
}
