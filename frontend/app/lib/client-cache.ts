/**
 * Browser cache of loader responses. Going back to a page, undoing a filter or repeating a search does not
 * call the server again (nor spend the API's request limit) for a few minutes.
 *
 * Kept in memory and in sessionStorage: it lasts while the tab is open, survives a reload and does not leak
 * to other tabs. The data is public (the Chamber's open data), so it is not encrypted: the key would have
 * to live in the browser itself, within reach of anyone reading the cache.
 *
 * Only for loaders that return plain JSON: no promises (streaming) and no provisional responses
 * (202, "buscando na Câmara"), which must be requested again.
 *
 * @module ~/lib/client-cache
 * @layer infra
 */

const TTL_MS = 2 * 60_000;
const MAX = 60;
const PREFIX = "nexo:cache:";

type CacheEntry = { expira: number; dados: unknown };

const memory = new Map<string, CacheEntry>();

// When the tab opens, discard whatever expired since the last visit.
try {
  const now = Date.now();
  for (const key of Object.keys(sessionStorage)) {
    if (!key.startsWith(PREFIX)) continue;
    const entry = JSON.parse(sessionStorage.getItem(key) ?? "null") as CacheEntry | null;
    if (!entry || entry.expira <= now) sessionStorage.removeItem(key);
  }
} catch {
  // There is no sessionStorage on the server; in the browser, it may be blocked.
}

/**
 * Body of a cached `clientLoader`. The route passes its own arguments (so the data type comes from its
 * loader) and a name, because the layout and the child tab answer for the same URL:
 * `export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("frentes", args);`
 */
export async function withCache<T>(route: string, { request, serverLoader }: { request: Request; serverLoader: () => Promise<T> }) {
  const url = new URL(request.url);
  const key = `${PREFIX}${route}:${url.pathname}${url.search}`;
  const stored = read(key);
  if (stored) return stored.dados as T;

  // Errors are not cached: the ErrorBoundary shows them and "Tentar de novo" calls the server.
  const data = await serverLoader();
  persist(key, { expira: Date.now() + TTL_MS, dados: data });
  return data;
}

function read(key: string): CacheEntry | null {
  const now = Date.now();
  let entry = memory.get(key) ?? null;
  if (!entry) {
    try {
      const text = sessionStorage.getItem(key);
      entry = text ? (JSON.parse(text) as CacheEntry) : null;
    } catch {
      // sessionStorage blocked (private mode) or corrupted entry
      entry = null;
    }
  }
  if (!entry || entry.expira <= now) {
    remove(key);
    return null;
  }
  // Reinsert at the end: the Map stays ordered from least to most recently used.
  memory.delete(key);
  memory.set(key, entry);
  return entry;
}

function persist(key: string, entry: CacheEntry) {
  memory.set(key, entry);
  while (memory.size > MAX) remove(memory.keys().next().value!);
  try {
    sessionStorage.setItem(key, JSON.stringify(entry));
  } catch {
    // Quota full or storage blocked: clear our own entries and continue with memory only.
    clearStorage();
  }
}

function remove(key: string) {
  memory.delete(key);
  try {
    sessionStorage.removeItem(key);
  } catch {
    // no storage, memory only
  }
}

function clearStorage() {
  try {
    for (const key of Object.keys(sessionStorage)) if (key.startsWith(PREFIX)) sessionStorage.removeItem(key);
  } catch {
    // no storage, memory only
  }
}
