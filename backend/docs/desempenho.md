# Performance

How the system keeps response times and resource use bounded on a single small server: where the expensive work is,
what limits it, and the trade-offs. Values are the defaults in `application.properties` and `implantacao/compose.yaml`.
The labels B1 to B3 are cited by code comments.

## Where the cost is

Most pages are cheap, indexed reads. The expensive work is in the **analyses**: the deputies' proximity map (vote
matrix, MDS and k-medoids), the overlap between parliamentary fronts (about 51 thousand Jaccard pairs), the
bottlenecks in the processing of proposals, and the outlier lab and unusual expense entries (a full year of
expenses). A cold computation takes seconds; a cached one, no database work at all.

## Backend

### Caches

`infrastructure/cache/CacheConfig.java` registers one Caffeine cache per query family, each with its own entry cap
(from 1 for the current term to 1000 for deputy pages; 3 for the large vote matrices) and a 24-hour write expiry as a
safety net. Keys derive from API parameters, so the caps bound the memory any client can make the cache use.
`@Cacheable(sync = true)` collapses concurrent identical requests into one computation.

The data only changes in the data loads, so `SynchronizationService` clears every cache, and purges the Cloudflare
cache, after a load that wrote data. A load that changed nothing keeps them.

### Heavy-query limit

`application/service/HeavyQueries.java` is a fair semaphore around the analyses: at most
`nexopublico.pesadas.simultaneas=2` computations at a time, out of a Hikari pool of 10 connections, so the analyses
never starve the light queries. A request waits up to `nexopublico.pesadas.espera=2s` for a slot and then gets **503
with `Retry-After`** (`ServiceBusyException`). The slot is taken before the transaction opens, so a waiting request
holds no connection. The transaction is read-only with a 30 s timeout. The limit is reentrant: an analysis that calls
another reuses its slot instead of deadlocking. Only cache misses reach it.

**B1. Warm-up at startup.** `presentation/scheduling/CacheWarmUp.java` computes the default views in the background
after boot (proximity map of the current term, outlier lab of the expenses year, bottlenecks of the proceedings year),
so the first visitor after a restart neither pays the cold computation nor meets a taken slot. Off with
`NEXO_AQUECIMENTO_CACHES=false` and in tests. It runs only at startup: after a data load clears the caches, the first
request for each analysis computes it again.

**B2. Read, then compute without a connection.** `HeavyQueries.execute(reading, calculation)` runs only the database
read inside the transaction and the CPU work after it, still holding the slot. The proximity map and the front overlap
use it, so a connection is not held idle during the computation. The bottlenecks and unusual entries are database-bound
(the query is the work) and keep the single-block form; the outlier lab reads the year's values through the limit
(`ValuesByCategory`) and computes outside it.

**B3. Visible limit.** Every 503 from the limit is logged (`Service busy (503)` in `ErrorHandling`), to show whether
the limit is hit in real use before changing it.

### Database access

- Hikari pool of 10, inside Postgres' `max_connections=40` (the rest covers Flyway and maintenance).
- `plan_cache_mode=force_custom_plan`: the list queries have optional filters (`CAST(:x AS ...) IS NULL OR ...`), and a
  generic prepared-statement plan ignores the indexes for them. Each execution is planned with its parameters.
- Page views are counted in memory (`VisitCounter`) and written in one batch every 15 s, instead of every view
  updating the same row of the day and queueing on its lock.

### HTTP caching

`CacheHttpFilter` sets `Cache-Control` and a weak `ETag` on successful `GET`s of the public API (reference data 10 min,
`/api/sobre/*` 1 min, queries 2 min, with `stale-while-revalidate`) and answers `If-None-Match` with 304. Everything
else gets `no-store`. Cloudflare caches `/api/` by these headers.

## Frontend and edge

Paths under `frontend/app/`.

- **Server.** `infra/backend/http-backend.server.ts` puts every backend call behind a bulkhead per kind of call
  (visitors, shared queries, accounts, admin, visit notifications), so a burst of one kind cannot starve the others;
  shared queries are cached and deduplicated in a bounded promise cache (1000 entries). The site runs
  `NEXO_FRONTEND_REPLICAS=2` Node processes, one per core, and Caddy sends each visitor to the same one.
- **Browser.** `lib/client-cache.ts` keeps `clientLoader` results for 2 minutes, at most 60 entries, in memory and
  `sessionStorage`. The proximity map (`components/analyses.tsx`, `ScatterMap`) memoizes its ~500 points apart from
  the hovered one and only re-renders when the nearest point changes, so a mouse move updates one SVG node.
- **Edge.** Caddy compresses with `zstd`/`gzip`. With `NEXO_CACHE_BORDA` set, public pages that set no cookie get
  `s-maxage` and `stale-while-revalidate` (`lib/edge-cache.server.ts`), and Cloudflare, which bypasses requests
  carrying the session cookie, serves them without reaching the server until the next data load purges them
  ([`implantacao/README.md`](../implantacao/README.md), section 3).

## Accounts

- **Argon2id** (Spring Security defaults) makes each sign-in cost a deliberate fraction of a second; it is the point
  of a password hash, not a defect.
- **Pwned Passwords** is a synchronous call at sign-up and password change, with a 3 s timeout and fail-open. Where
  the API is slow to reach (local development), `NEXO_VERIFICAR_SENHA_VAZADA=false` turns it off so it does not add
  the timeout to each request.
- **SMTP.** JavaMail would resolve the local host name for every `EHLO`, which hangs on machines with slow reverse
  DNS; `NEXO_SMTP_LOCALHOST` (default `localhost`) fixes the name. The local Mailpit runs with
  `MP_SMTP_DISABLE_RDNS=true` for the same reason. Connect timeout 5 s, read and write 10 s. A mail outage answers 503
  to code requests only and does not mark the backend unhealthy.

## Single instance by design

The backend runs one instance. The Caffeine caches, the rate-limit buckets (`RateLimitFilter`), the account limits
(`AccountLimits`), the pending visit counts and their daily salt, the data load lock and the admin queue all live in
memory. Running more instances would need a shared store (for example Redis) for them; for this load, one instance
with B1 and B2 is the simpler choice. The frontend scales by processes instead, because its per-visitor state goes
with the visitor's sticky process.

Not implemented: a second semaphore sized by CPU cores for the computation part of B2, which would let reads and
computations be limited separately.

## How to measure

- **Analyses.** Right after a restart with `NEXO_AQUECIMENTO_CACHES=false`, call the default analysis routes
  concurrently (`curl -w "%{time_total}"` with `xargs -P`) and count the 503s; repeat with the warm-up on.
- **Queries.** `pg_stat_statements` (loaded in production) gives the cost of each query; the 503 log lines of B3 show
  whether the heavy-query limit is reached.
- **Browser.** DevTools, *Performance*: record a few seconds of hovering over the proximity map and look for long
  tasks (over 50 ms).
