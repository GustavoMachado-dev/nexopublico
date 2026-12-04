/**
 * Contract of the site's gateway to the backend (Clean Architecture: an outbound port). The use cases in app/server
 * and the account, panel and counting modules depend only on these types; infra/backend implements them over HTTP,
 * and infra/container.server picks the implementation. Nothing here knows fetch, Node or React Router.
 *
 * Failures reject with the route error the pages already understand (Problem Details, RFC 9457, with the HTTP
 * status), which the route's ErrorBoundary renders.
 *
 * @module ~/core/ports/backend
 * @layer core
 */

/**
 * On whose behalf a call is made: the visitor's request, reduced to what the gateway reads (interface segregation).
 * A Fetch `Request` satisfies it, so loaders pass their `request` as is; tests pass a plain object.
 */
export interface Caller {
  /** Ends the call (and any wait for a free slot) when the visitor leaves the page. */
  readonly signal: AbortSignal;
  /** Read-only access to the request headers: the visitor's IP, written by the reverse proxy. */
  readonly headers: { get(name: string): string | null };
}

/** A single query string value; null, undefined and "" are left out of the URL. */
export type QueryValue = string | number | boolean | null | undefined;

/**
 * Query string of a call. URLSearchParams is sent as is (repeated keys such as tipo=PL&tipo=PEC are kept); in an
 * object, null, undefined and "" are left out and arrays become repeated keys.
 */
export type QueryParameters = URLSearchParams | Readonly<Record<string, QueryValue | readonly QueryValue[]>>;

/** Result of a resource the backend may still be fetching from the Chamber (202 + Retry-After). */
export type MaybeLoading<T> = { loading: false; data: T } | { loading: true; retryInSeconds: number; message: string };

/**
 * A backend answer returned without interpretation, for callers that treat 4xx as expected outcomes (account forms,
 * panel queue). A Fetch `Response` satisfies it.
 */
export interface BackendReply {
  readonly status: number;
  readonly ok: boolean;
  readonly statusText: string;
  text(): Promise<string>;
  json(): Promise<unknown>;
}

/** Public API (/api). */
export interface PublicBackend {
  /** On behalf of a visitor: the backend applies the request limit to the visitor's IP, not to the site's server. */
  get<T>(caller: Caller, path: string, parameters?: QueryParameters): Promise<T>;
  /** Like {@link get}, but a 202 ("requested from the Chamber") is a result instead of an error. */
  getOrAwait<T>(caller: Caller, path: string, parameters?: QueryParameters): Promise<MaybeLoading<T>>;
  /**
   * Shared between visitors and kept in memory for `ttlSeconds`, for data that changes only with the data loads.
   * Concurrent calls with the same path and parameters become a single backend call (single flight).
   */
  getShared<T>(path: string, ttlSeconds: number, parameters?: QueryParameters): Promise<T>;
}

/** Routes under /interno, with the site's server credential. Without the credential configured, they fail. */
export interface InternalBackend {
  get<T>(path: string, parameters?: QueryParameters): Promise<T>;
  post(path: string, body: unknown): Promise<BackendReply>;
  /**
   * Fire-and-forget POST (visit and file-access counting). Returns immediately and never fails. Records wait in a
   * bounded queue of their own, never in front of the pages; when that queue is full or the wait runs out (the backend
   * is overloaded), the record is dropped. Without the credential configured, nothing is sent.
   */
  notify(path: string, body: unknown): void;
}

/** Routes under /admin, with the admin credential (only the panel uses them). */
export interface AdminBackend {
  get<T>(path: string, parameters?: QueryParameters): Promise<T>;
  send(method: "POST" | "DELETE", path: string, parameters?: QueryParameters): Promise<BackendReply>;
}

/** The whole gateway: public calls at the top level, the authenticated areas as their own facets. */
export interface BackendGateway extends PublicBackend {
  readonly internal: InternalBackend;
  readonly admin: AdminBackend;
}
