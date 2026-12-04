/**
 * HTTP adapter of the BackendGateway port: the only code that talks to the backend. The browser never does; this
 * server reaches the API over the internal network (NEXO_API_URL), so there is no CORS.
 *
 * Resource use. Every call goes through a bulkhead — a semaphore per kind of call — so one kind cannot exhaust the
 * others: a burst of visitors' pages cannot starve the panel, and slow visit counting never queues behind pages.
 *
 *   bulkhead   holders           waiting                              when there is no slot
 *   visitors   concurrency       up to waitMs, at most 8×concurrency  503 + Retry-After (the visitor retries)
 *   shared     concurrency / 4   up to waitMs                         503 (and the cache entry is dropped)
 *   internal   8                 up to waitMs                         503
 *   session    8                 up to waitMs                         503
 *   admin      2                 up to waitMs                         503
 *   notify     4                 up to 5 s, at most 64 waiting        the record is dropped (load shedding)
 *
 * The internal calls made on behalf of a signed-in person (the body carries the session token) use the session
 * bulkhead; sign-in, sign-up and recovery, the expensive account calls that anyone can repeat, use the internal one. A
 * burst of those cannot keep signed-in people from their pages (security report 20, M1).
 *
 * Notifications wait in a queue of their own: the page never awaits them, so a short wait costs it nothing and keeps
 * visit counts accurate while the backend is merely slow; only a full queue or an expired wait (real overload) drops
 * a record. Measured in docs/relatorios/09: without the queue, 10–18% of visits were lost under normal load.
 *
 * The wait for a slot observes the visitor's AbortSignal: whoever left the page stops waiting at once. Errors become
 * route errors with Problem Details (RFC 9457), which the route's ErrorBoundary shows (404, 400, 429 with Retry-After,
 * 503 and the API down).
 *
 * @module ~/infra/backend/http-backend.server
 * @layer infra
 */
import { data } from "react-router";
import { ExpiringPromiseCache } from "~/core/concurrency/expiring-promise-cache";
import { Semaphore, SemaphoreSaturatedError, type Release } from "~/core/concurrency/semaphore";
import type { AdminBackend, BackendGateway, Caller, InternalBackend, MaybeLoading, QueryParameters } from "~/core/ports/backend";
import type { Logger } from "~/core/ports/logger";
import type { Problem } from "~/lib/problem";

/** User and password of an HTTP Basic credential (/interno, /admin). */
export type BasicCredential = { readonly user: string; readonly password: string };

/** Dependencies and limits of the HTTP gateway, assembled by the composition root. */
export interface HttpBackendOptions {
  baseUrl: string;
  timeoutMs: number;
  /** Visitors' calls running at the same time; the other bulkheads derive from it or are fixed. */
  concurrency: number;
  /** How long a call may wait for a free slot before answering 503. */
  waitMs: number;
  /** /interno credential (NEXO_INTERNO_*); null when not configured. */
  internal: BasicCredential | null;
  /** /admin credential (panel); null when the panel is off. */
  admin: BasicCredential | null;
  logger: Logger;
  visitorIp: (caller: Caller) => string;
  /** Request id of the ambient context, forwarded so the backend's log lines carry the same id. */
  requestId: () => string | undefined;
  fetch?: typeof fetch;
  now?: () => number;
}

type Method = "GET" | "POST" | "DELETE";

type OutgoingCall = {
  bulkhead: string;
  method: Method;
  path: string;
  parameters?: QueryParameters;
  body?: unknown;
  headers?: Record<string, string>;
  signal?: AbortSignal;
  timeoutMs?: number;
};

type Bulkhead = { readonly name: string; readonly slots: Semaphore };

const REQUEST_ID_HEADER = "X-Request-Id";
const SHARED_CACHE_ENTRIES = 1000;
const NOTIFY_SLOTS = 4;
const NOTIFY_QUEUE = 64;
const NOTIFY_WAIT_MS = 5000;
const NOTIFY_TIMEOUT_MS = 3000;
const SLOW_CALL_MS = 2000;
const BUSY_RETRY_SECONDS = 5;
const DROP_REPORT_INTERVAL_MS = 60_000;

/**
 * HTTP implementation of the backend gateway, with one bulkhead per kind of call.
 *
 * @concurrency Six semaphores (visitors, shared, internal, session, admin, notify) bound the calls in flight; a call
 * never holds two permits, so the bulkheads cannot deadlock.
 * @sideEffects Network calls to the backend; writes `backend.*` log records.
 */
export class HttpBackend implements BackendGateway {
  readonly internal: InternalBackend;
  readonly admin: AdminBackend;

  readonly #options: HttpBackendOptions;
  readonly #log: Logger;
  readonly #fetch: typeof fetch;
  readonly #now: () => number;
  readonly #cache = new ExpiringPromiseCache<unknown>(SHARED_CACHE_ENTRIES);
  readonly #visitors: Bulkhead;
  readonly #shared: Bulkhead;
  readonly #internalCalls: Bulkhead;
  readonly #sessionCalls: Bulkhead;
  readonly #adminCalls: Bulkhead;
  readonly #notifications: Semaphore;
  #dropped = 0;
  #lastDropReport = Number.NEGATIVE_INFINITY;

  constructor(options: HttpBackendOptions) {
    this.#options = options;
    this.#log = options.logger;
    this.#fetch = options.fetch ?? fetch;
    this.#now = options.now ?? (() => performance.now());
    this.#visitors = { name: "visitors", slots: new Semaphore(options.concurrency, options.concurrency * 8) };
    this.#shared = { name: "shared", slots: new Semaphore(Math.max(2, Math.ceil(options.concurrency / 4))) };
    this.#internalCalls = { name: "internal", slots: new Semaphore(8) };
    this.#sessionCalls = { name: "session", slots: new Semaphore(8) };
    this.#adminCalls = { name: "admin", slots: new Semaphore(2) };
    this.#notifications = new Semaphore(NOTIFY_SLOTS, NOTIFY_QUEUE);

    this.internal = {
      get: <T>(path: string, parameters?: QueryParameters) =>
        this.#guard(this.#internalCalls, undefined, () =>
          this.#send({ bulkhead: "internal", method: "GET", path, parameters, headers: this.#basic(this.#internalCredential()) }).then((r) =>
            this.#read<T>(r, path),
          ),
        ),
      post: (path, body) => {
        const bulkhead = carriesSession(body) ? this.#sessionCalls : this.#internalCalls;
        return this.#guard(bulkhead, undefined, () =>
          this.#send({ bulkhead: bulkhead.name, method: "POST", path, body, headers: this.#basic(this.#internalCredential()) }),
        );
      },
      notify: (path, body) => this.#notify(path, body),
    };

    this.admin = {
      get: <T>(path: string, parameters?: QueryParameters) =>
        this.#guard(this.#adminCalls, undefined, () =>
          this.#send({ bulkhead: "admin", method: "GET", path, parameters, headers: this.#basic(this.#adminCredential()) }).then((r) =>
            this.#read<T>(r, path),
          ),
        ),
      send: (method, path, parameters) =>
        this.#guard(this.#adminCalls, undefined, () =>
          this.#send({ bulkhead: "admin", method, path, parameters, headers: this.#basic(this.#adminCredential()) }),
        ),
    };
  }

  get<T>(caller: Caller, path: string, parameters?: QueryParameters): Promise<T> {
    return this.#guard(this.#visitors, caller.signal, async () => this.#read<T>(await this.#visitorCall(caller, path, parameters), path));
  }

  getOrAwait<T>(caller: Caller, path: string, parameters?: QueryParameters): Promise<MaybeLoading<T>> {
    return this.#guard(this.#visitors, caller.signal, async () => {
      const reply = await this.#visitorCall(caller, path, parameters);
      if (reply.status === 200) return { loading: false, data: (await reply.json()) as T };
      if (reply.status === 202) {
        const problem = await readProblem(reply);
        return {
          loading: true,
          retryInSeconds: seconds(reply.headers.get("Retry-After"), 20),
          message: problem.detail ?? "Pedimos este dado à Câmara. Ele aparece em instantes.",
        };
      }
      throw await this.#error(reply, path);
    });
  }

  /**
   * The promise is shared between visitors, so it uses no request's signal: if whoever asked first leaves the page,
   * the call continues for the others waiting on it.
   */
  getShared<T>(path: string, ttlSeconds: number, parameters?: QueryParameters): Promise<T> {
    const key = `${path}?${queryString(parameters)}`;
    return this.#cache.getOrCreate(key, ttlSeconds * 1000, () =>
      this.#guard(this.#shared, undefined, async () =>
        this.#read<T>(await this.#send({ bulkhead: "shared", method: "GET", path, parameters, headers: this.#visitorHeaders(null) }), path),
      ),
    ) as Promise<T>;
  }

  // ---------------------------------------------------------------- internals

  /** Holds a slot of the bulkhead while the task runs; without a slot in time, 503. */
  async #guard<T>(bulkhead: Bulkhead, signal: AbortSignal | undefined, task: () => Promise<T>): Promise<T> {
    let release: Release;
    try {
      release = await bulkhead.slots.acquire({ signal, timeoutMs: this.#options.waitMs });
    } catch (e) {
      if (signal?.aborted) throw e;
      this.#log.warn("backend.saturated", {
        bulkhead: bulkhead.name,
        capacity: bulkhead.slots.capacity,
        waiting: bulkhead.slots.waiting,
        reason: e instanceof SemaphoreSaturatedError ? "queue_full" : "wait_timeout",
      });
      throw busy();
    }
    try {
      return await task();
    } finally {
      release();
    }
  }

  #visitorCall(caller: Caller, path: string, parameters?: QueryParameters) {
    return this.#send({ bulkhead: "visitors", method: "GET", path, parameters, headers: this.#visitorHeaders(caller), signal: caller.signal });
  }

  /**
   * With the internal credential, the backend applies the request limit to the visitor's IP, not to this server's
   * IP (which would be a single bucket for everyone). Without a visitor (shared calls), no limit.
   */
  #visitorHeaders(caller: Caller | null): Record<string, string> {
    const internal = this.#options.internal;
    if (!internal) return {};
    const headers: Record<string, string> = { "X-Nexo-Interno": internal.password };
    const ip = caller ? this.#options.visitorIp(caller) : "";
    if (ip) headers["X-Nexo-Visitante"] = ip;
    return headers;
  }

  async #send(call: OutgoingCall): Promise<Response> {
    const headers: Record<string, string> = { Accept: "application/json", ...call.headers };
    const requestId = this.#options.requestId();
    if (requestId) headers[REQUEST_ID_HEADER] = requestId;
    if (call.body !== undefined) headers["Content-Type"] = "application/json";
    const timeout = AbortSignal.timeout(call.timeoutMs ?? this.#options.timeoutMs);
    const started = this.#now();
    try {
      const reply = await this.#fetch(this.#url(call.path, call.parameters), {
        method: call.method,
        headers,
        body: call.body === undefined ? undefined : JSON.stringify(call.body),
        signal: call.signal ? AbortSignal.any([call.signal, timeout]) : timeout,
      });
      this.#observe(call, reply.status, started);
      return reply;
    } catch (e) {
      if (call.signal?.aborted) throw e;
      const timedOut = e instanceof DOMException && e.name === "TimeoutError";
      this.#log.error("backend.unreachable", {
        bulkhead: call.bulkhead,
        method: call.method,
        path: call.path,
        timedOut,
        ms: this.#elapsed(started),
        // fetch reports "fetch failed"; the network reason (ECONNREFUSED, ENOTFOUND...) is in its cause.
        code: (e as { cause?: { code?: string } }).cause?.code,
        cause: e,
      });
      throw data<Problem>(
        {
          title: timedOut ? "A consulta demorou demais" : "Dados indisponíveis",
          detail: timedOut
            ? "O servidor de dados não respondeu a tempo. Tente de novo em instantes."
            : "Não foi possível falar com o servidor de dados. Tente de novo em instantes.",
          status: timedOut ? 504 : 502,
        },
        { status: timedOut ? 504 : 502 },
      );
    }
  }

  /** Every call at debug; slow ones at info, so latency problems show up at the default level. */
  #observe(call: OutgoingCall, status: number, started: number) {
    const ms = this.#elapsed(started);
    const fields = { bulkhead: call.bulkhead, method: call.method, path: call.path, status, ms };
    if (ms >= SLOW_CALL_MS) this.#log.info("backend.slow_call", fields);
    else this.#log.debug("backend.call", fields);
  }

  async #read<T>(reply: Response, path: string): Promise<T> {
    if (reply.status === 200) return (await reply.json()) as T;
    throw await this.#error(reply, path);
  }

  async #error(reply: Response, path: string) {
    const problem = await readProblem(reply);
    const headers = new Headers();
    const retry = reply.headers.get("Retry-After");
    if (retry) {
      headers.set("Retry-After", retry);
      problem.retryAfter = seconds(retry, 10);
    }
    if (reply.status >= 500) this.#log.error("backend.error_status", { path, status: reply.status, title: problem.title });
    return data<Problem>(problem, { status: reply.status, headers });
  }

  #notify(path: string, body: unknown) {
    const credential = this.#options.internal;
    if (!credential) return;
    this.#notifications.acquire({ timeoutMs: NOTIFY_WAIT_MS }).then(
      (release) =>
        this.#send({ bulkhead: "notify", method: "POST", path, body, headers: this.#basic(credential), timeoutMs: NOTIFY_TIMEOUT_MS })
          .then((reply) => reply.body?.cancel())
          .catch((e) => this.#log.debug("backend.notify_failed", { path, cause: e }))
          .finally(release),
      // Queue full or wait expired: the backend is overloaded, and the record is the first thing to give up.
      () => this.#reportDrop(path),
    );
  }

  /** Drops are counted and reported at most once a minute: under load they happen in bursts. */
  #reportDrop(path: string) {
    this.#dropped++;
    const now = this.#now();
    if (now - this.#lastDropReport < DROP_REPORT_INTERVAL_MS) return;
    this.#log.warn("backend.notify_dropped", { path, dropped: this.#dropped });
    this.#dropped = 0;
    this.#lastDropReport = now;
  }

  #url(path: string, parameters?: QueryParameters) {
    const query = queryString(parameters);
    return `${this.#options.baseUrl}${path}${query ? `?${query}` : ""}`;
  }

  #basic({ user, password }: BasicCredential): Record<string, string> {
    return { Authorization: `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}` };
  }

  #internalCredential(): BasicCredential {
    if (!this.#options.internal) throw new Error("NEXO_INTERNO_SENHA ausente");
    return this.#options.internal;
  }

  #adminCredential(): BasicCredential {
    if (!this.#options.admin) throw new Error("Painel desligado (NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA ausentes)");
    return this.#options.admin;
  }

  #elapsed(started: number) {
    return Math.round(this.#now() - started);
  }
}

/** Query string of the parameters: null, undefined and "" are left out; arrays become repeated keys. */
export function queryString(parameters?: QueryParameters): string {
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

/** Whether an internal call is on behalf of a signed-in person: its body carries the session token. */
function carriesSession(body: unknown): boolean {
  return typeof body === "object" && body !== null && typeof (body as { sessao?: unknown }).sessao === "string";
}

function busy() {
  return data<Problem>(
    {
      title: "Muitas consultas ao mesmo tempo",
      detail: "O servidor está atendendo muitas páginas agora. Tente de novo em alguns segundos.",
      status: 503,
      retryAfter: BUSY_RETRY_SECONDS,
    },
    { status: 503, headers: { "Retry-After": String(BUSY_RETRY_SECONDS) } },
  );
}

async function readProblem(reply: Response): Promise<Problem> {
  try {
    const body = (await reply.json()) as Problem;
    return { ...body, status: reply.status };
  } catch {
    return { status: reply.status, title: reply.statusText };
  }
}

function seconds(value: string | null, fallback: number): number {
  const n = Number(value);
  return Number.isFinite(n) && n > 0 ? n : fallback;
}
