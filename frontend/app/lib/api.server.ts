import { data } from "react-router";
import { config } from "./config.server";
import type { Problem } from "./problema";

/**
 * Backend API client, used only in loaders (on the server). The browser never talks to the API
 * directly: the address comes from NEXO_API_URL and needs no CORS.
 *
 * Errors become responses thrown with `data(problem, { status })`, which the route's ErrorBoundary shows
 * (404, 400, 429 with Retry-After, 503 and API down).
 */

const BASE = (process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, "");
const TIMEOUT_MS = Number(process.env.NEXO_API_TIMEOUT_MS ?? 20_000);

type ParameterValue = string | number | boolean | null | undefined;
export type Parameters = URLSearchParams | Record<string, ParameterValue | ParameterValue[]>;

/** Result of a resource that may be being loaded from the Chamber (202 + Retry-After). */
export type MaybeLoading<T> =
  | { carregando: false; dados: T }
  | { carregando: true; tentarEmSegundos: number; mensagem: string };

export function get<T>(request: Request, path: string, parameters?: Parameters): Promise<T> {
  return read<T>(call(request, path, parameters));
}

/** Like {@link get}, but returns the 202 ("requested from the Chamber") instead of treating it as an error. */
export async function getOrAwait<T>(
  request: Request,
  path: string,
  parameters?: Parameters,
): Promise<MaybeLoading<T>> {
  const reply = await call(request, path, parameters);
  if (reply.status === 200) return { carregando: false, dados: (await reply.json()) as T };
  if (reply.status === 202) {
    const problem = await readProblem(reply);
    return {
      carregando: true,
      tentarEmSegundos: seconds(reply.headers.get("Retry-After"), 20),
      mensagem: problem.detail ?? "Pedimos este dado à Câmara. Ele aparece em instantes.",
    };
  }
  throw await error(reply);
}

/**
 * Rarely changing data (references, data load status) stays in memory for a few minutes, so as not to
 * spend the request limit on every page.
 *
 * The promise is shared between visitors, so it does not use any request's signal: if whoever asked
 * first leaves the page, the query continues for the others waiting on it.
 *
 * Capped at MAX_ENTRIES: some keys come from URL ids (preview images, feeds, embedded charts), and
 * without a cap the cache would grow with every new id. Above it, expired entries are evicted and, if
 * space is still short, the oldest ones.
 */
const MAX_ENTRIES = 1000;
const cache = new Map<string, { expira: number; valor: Promise<unknown> }>();

export function getWithCache<T>(path: string, ttlSeconds: number, parameters?: Parameters): Promise<T> {
  const key = path + "?" + buildQuery(parameters);
  const now = Date.now();
  const current = cache.get(key);
  if (current && current.expira > now) return current.valor as Promise<T>;

  const value = read<T>(call(null, path, parameters));
  cache.delete(key); // reinserted at the end: Map order is insertion order, and the oldest are evicted first
  cache.set(key, { expira: now + ttlSeconds * 1000, valor: value });
  if (cache.size > MAX_ENTRIES) releaseCache(now);
  // Only removes its own entry: a late failure must not delete the query that has already replaced it.
  value.catch(() => {
    if (cache.get(key)?.valor === value) cache.delete(key);
  });
  return value;
}

// ---------------------------------------------------------------- internals

function releaseCache(now: number) {
  for (const [key, entry] of cache) if (entry.expira <= now) cache.delete(key);
  for (const key of cache.keys()) {
    if (cache.size <= MAX_ENTRIES) break;
    cache.delete(key);
  }
}

async function read<T>(call: Promise<Response>): Promise<T> {
  const reply = await call;
  if (reply.status === 200) return (await reply.json()) as T;
  throw await error(reply);
}

/** Without `request` (shared cache queries), only the timeout ends the call. */
async function call(request: Request | null, path: string, parameters?: Parameters): Promise<Response> {
  const query = buildQuery(parameters);
  const url = `${BASE}${path}${query ? `?${query}` : ""}`;
  const headers: Record<string, string> = { Accept: "application/json" };
  // With the internal credential, the backend applies the request limit to the visitor's IP, not to this
  // server's IP (which would be a single bucket for everyone). Without a visitor (shared queries), no limit.
  if (config.interno) {
    headers["X-Nexo-Interno"] = config.interno.senha;
    const visitor = request ? visitorIp(request) : "";
    if (visitor) headers["X-Nexo-Visitante"] = visitor;
  }

  try {
    return await fetch(url, {
      headers,
      signal: request ? AbortSignal.any([request.signal, AbortSignal.timeout(TIMEOUT_MS)]) : AbortSignal.timeout(TIMEOUT_MS),
    });
  } catch (e) {
    if (request?.signal.aborted) throw e;
    console.error(`[api] failed to call ${url}:`, e);
    const time = e instanceof DOMException && e.name === "TimeoutError";
    throw data<Problem>(
      {
        title: time ? "A consulta demorou demais" : "Dados indisponíveis",
        detail: time
          ? "O servidor de dados não respondeu a tempo. Tente de novo em instantes."
          : "Não foi possível falar com o servidor de dados. Tente de novo em instantes.",
        status: time ? 504 : 502,
      },
      { status: time ? 504 : 502 },
    );
  }
}

/**
 * Visitor's IP, read from the header the reverse proxy overwrites (NEXO_CABECALHO_IP). Without a proxy, the
 * React Router server does not expose the connection IP, and the result is empty. Headers the browser itself can
 * send (like the first IP of X-Forwarded-For) are not used.
 */
export function visitorIp(request: Request): string {
  if (!config.cabecalhoIp) return "";
  return (request.headers.get(config.cabecalhoIp) ?? "").trim().slice(0, 64);
}

export function buildQuery(parameters?: Parameters): string {
  if (!parameters) return "";
  if (parameters instanceof URLSearchParams) return parameters.toString();
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(parameters)) {
    for (const v of Array.isArray(value) ? value : [value]) {
      if (v != null && v !== "") query.append(key, String(v));
    }
  }
  return query.toString();
}

async function error(reply: Response) {
  const problem = await readProblem(reply);
  const headers = new Headers();
  const retry = reply.headers.get("Retry-After");
  if (retry) {
    headers.set("Retry-After", retry);
    problem.retryAfter = seconds(retry, 10);
  }
  if (reply.status >= 500) console.error(`[api] ${reply.status} at ${reply.url}:`, problem);
  return data<Problem>(problem, { status: reply.status, headers });
}

async function readProblem(reply: Response): Promise<Problem> {
  try {
    const body = (await reply.json()) as Problem;
    return { ...body, status: reply.status };
  } catch {
    return { status: reply.status, title: reply.statusText };
  }
}

function seconds(value: string | null, defaults: number): number {
  const n = Number(value);
  return Number.isFinite(n) && n > 0 ? n : defaults;
}

/**
 * Authenticated GET to an API /interno endpoint (NEXO_INTERNO_* credential), such as the sitemap index. Without
 * a configured credential, it fails: the caller responds 404.
 */
export async function getInternal<T>(path: string, parameters?: Parameters): Promise<T> {
  if (!config.interno) throw new Error("NEXO_INTERNO_SENHA ausente");
  const { usuario: user, senha: password } = config.interno;
  const query = buildQuery(parameters);
  return read<T>(
    fetch(`${BASE}${path}${query ? `?${query}` : ""}`, {
      headers: { Accept: "application/json", Authorization: `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}` },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    }),
  );
}

/**
 * Authenticated JSON POST to an API /interno endpoint, returning the response without interpreting the status
 * (the account routes treat 400, 401 and 429 as expected responses). Without a configured credential, it fails.
 */
export async function postInternalJson(path: string, body: unknown): Promise<Response> {
  if (!config.interno) throw new Error("NEXO_INTERNO_SENHA ausente");
  const { usuario: user, senha: password } = config.interno;
  return fetch(`${BASE}${path}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
      Authorization: `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}`,
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
}

/** Basic credential for /admin (only the site's server has it; never the browser). */
function adminAuthorization(): string {
  if (!config.painel) throw new Error("Painel desligado (NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA ausentes)");
  const { usuario: user, senha: password } = config.painel.admin;
  return `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}`;
}

/**
 * Authenticated GET to an API /admin endpoint (admin credential), for the panel. The backend does not expose
 * /admin through the public proxy; this call goes from the site's server over the internal network.
 */
export async function getAdmin<T>(path: string, parameters?: Parameters): Promise<T> {
  const query = buildQuery(parameters);
  return read<T>(
    fetch(`${BASE}${path}${query ? `?${query}` : ""}`, {
      headers: { Accept: "application/json", Authorization: adminAuthorization() },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    }),
  );
}

/**
 * Authenticated call (POST, DELETE…) to an API /admin endpoint, returning the response without interpreting the
 * status (the panel treats 202, 400 and 409 as expected responses). Data loads go into a queue: the backend
 * responds immediately.
 */
export async function sendAdmin(method: "POST" | "DELETE", path: string, parameters?: Parameters): Promise<Response> {
  const query = buildQuery(parameters);
  return fetch(`${BASE}${path}${query ? `?${query}` : ""}`, {
    method: method,
    headers: { Accept: "application/json", Authorization: adminAuthorization() },
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
}

/**
 * Authenticated POST to an API /interno endpoint (NEXO_INTERNO_* credential). Short and without error handling:
 * the caller decides whether to wait. Without a configured credential, nothing is sent.
 */
export async function postInternal(path: string, body: unknown): Promise<void> {
  if (!config.interno) return;
  const { usuario: user, senha: password } = config.interno;
  await fetch(`${BASE}${path}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}`,
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(3000),
  });
}
