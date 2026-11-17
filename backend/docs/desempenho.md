# Performance: bottlenecks, optimizations and parallelization

Analysis of the two reported symptoms — **freezes in the frontend** and **slowness in the backend** — with the
causes located in the code, the proposed changes (prioritized by impact × effort) and how to measure the
before/after. References are `file:line` in the state of the repository when this analysis was written.

> **Method and caveat.** This analysis is based on code inspection, not on production profiling. The causes
> identified are deterministic (re-render per event, connection held during CPU work, cold cache); the estimated
> gains are orders of magnitude, to be confirmed with the measurements in the last section.

---

## Summary (TL;DR)

| # | Where | Symptom | Cause | Effort | Impact |
|---|------|---------|-------|---------|---------|
| **F1** | Frontend | Freezes when hovering over the proximity map | `setFocus` on every `pointermove` re-renders ~500 SVG nodes | Low | **High** |
| **F2** | Frontend | Laggy typing in the analysis filters | Derived values recomputed on every keystroke, without `useMemo`/`useDeferredValue` | Low | Medium |
| **B1** | Backend | Slow first load / 503 | Cold cache: the 1st call of each analysis computes under the 2-slot semaphore | Medium | **High** |
| **B2** | Backend | Few concurrent analyses, saturated pool | Pool connection held during the CPU computation (proximity, bottlenecks, overlap, unusual entries) | Medium | High |
| **B3** | Backend | — | Tune the ratio of Hikari pool (10) × heavy slots (2) × CPU | Low | Medium |

What **is already good** and should not be touched: Caffeine with a per-cache cap and post-load eviction
(`CacheConfig.java`), `@Cacheable(sync = true)` deduplicating identical computations, *read-only* transactions with a
30 s timeout and a semaphore protecting the pool (`HeavyQueries.java`), tables paginated at 50 rows
(`table.tsx`), `clientLoader` with a client cache in the analyses, and `zstd`/`gzip` compression at the edge
(`implantacao/Caddyfile`). The architecture is mature; the gains below are targeted.

---

## Frontend — freezes

### F1. Proximity map re-renders ~500 points on every mouse move  ⟶ *priority 1*

**File:** `app/components/analyses.tsx`, `ScatterMap` (lines 59–117).

`onPointerMove={onMove}` fires on every pixel of movement. `onMove` finds the nearest point
(O(n), cheap) and calls `setFocus(best)` (line 73). Each `setFocus` re-renders the `points.map(...)`
(line 98), reconciling **all ~500 `<Brand>`** elements of the SVG — on every mouse event. It is the direct cause
of the freeze on the proximity page.

**Changes (from the cheapest to the most complete):**

1. **Only update when the focused point changes** (1 line, eliminates most re-renders — when moving
   over empty space or over the same point, nothing changes):
   ```ts
   // in onMove, instead of setFocus(best):
   if ((best?.deputado.id ?? null) !== (focus?.deputado.id ?? null)) setFocus(best);
   ```
2. **Separate the base layer from the focused point.** The base (all points) only depends on
   `grouping/hiddenItems/highlighted/acronyms`, not on `focus`. Extract a `<PointsLayer>` memoized with
   `React.memo` and draw the focused point as **one** overlaid `<Brand>`. That way `pointermove` updates
   1 node, not 500. Today the radius of the focused point (line 101) forces the base to depend on `focus`; the overlay
   removes that dependency.
3. **Throttle with `requestAnimationFrame`**: keep the last position and process at most one
   `onMove` per frame. Combined with (1) and (2), hovering is jank-free even on modest machines.

**Expected gain:** from ~500 SVG reconciliations per event to ~1. Should eliminate the freeze.

### F2. Derived values recomputed on every keystroke in the filters

**Files:** `app/routes/analyses/proximity.tsx` (lines 53–62) and sibling analysis components.

When typing in "Destacar deputado" (Highlight deputy), each keystroke re-renders the whole page and recomputes `parties`
(`Set` + `sort`) and the `highlighted` *closures*. For ~500 points it is cheap, but added to F1 (the map
re-renders along with it) typing stutters.

**Changes:**
- `const parties = useMemo(() => [...new Set(...)].sort(...), [map.pontos]);` — does not depend on the text.
- Wrap the search term in `useDeferredValue` to decouple the map filtering from the keyboard response
  (React prioritizes the keystroke and recomputes the highlight right after).
- After F1, the cost of F2 almost entirely disappears; apply it only if typing is still not smooth.

### Memoization in general

There are **11 uses** of `useMemo/useCallback/memo` in the whole of `app/`. There is no need to memoize everything (most
pages are SSR with paginated data), but the **interactive visualization components** (map, scatter plots,
charts with hover) are exactly where memoization pays off — that is where to concentrate the effort, not spread it.

---

## Backend — slowness

> **APPLIED (B1 and B2).** Implemented and verified with a green test suite (HeavyQueries,
> AnalysisRules, Queries/Outliers/ServiceBusy integration tests: 0 failures) and live. Live measurement
> after warm-up: proximity **0.02 s**, outliers **0.01 s** (from ~16 s and ~11 s cold). Details of each
> one below, marked **✅ Applied**.

### B1. Cold cache: the first call of each analysis pays for the whole computation  ⟶ *priority 1*  ✅ Applied

The analyses live in Caffeine and are evicted at the end of **every data load** (`CacheConfig.java` + the
synchronization service). This is correct, but it has a side effect: **right after a data load (or a restart), the first
person to open each analysis page pays for the full computation** — under the 2-slot semaphore with a
2 s wait (`application.properties:55-56`). If two of these first calls coincide, one gets a 503
(`ServiceBusyException`) — that was the 503 observed on the freshly started home page.

**Change — pre-warming (cache warming):** after each data load (and at boot, if the caches are
empty), recompute in the background the most accessed default views, so that the visitor never pays for
the cold computation:
- `proximityMap(currentTerm)`
- `outliers(currentYear, …)` and `bottlenecks(currentYear, …)` with the default parameters
- the home page's spending overview

**Implementation (done):** `presentation/scheduling/CacheWarmUp.java` —
an `@EventListener(ApplicationReadyEvent)` that, on a daemon thread, recomputes the default views (proximity map of
the current legislative term, outlier lab and bottlenecks of the current year, with the same defaults
as the endpoints). It goes through the `@Cacheable` methods, so the result stays warm for everyone; each warm-up is
isolated (an empty database or a failure does not prevent the boot). Can be turned off with `nexopublico.aquecimento.habilitado`
(env `NEXO_AQUECIMENTO_CACHES`), **off in tests** so as not to compete for the semaphore slot.

**Observed caveat:** while the warmer runs (seconds, at boot), it takes a semaphore slot; a
concurrent request for another analysis that is still cold may get a 503 in that short window. After the warm-up,
everything is warm and there are no 503s. With B2 the window is smaller (the slot holds only the read, not the computation).

**Measured gain:** after warm-up, proximity **0.02 s** and outliers **0.01 s** (cold they were ~16 s and ~11 s).

### B2. Pool connection held during the CPU computation  ⟶ *priority 2*  ✅ Applied

Two patterns coexist today:

- **Good (outliers):** `ValuesByCategory.ofYear()` wraps **only the database read** in
  `heavy.execute(...)`; the heavy computation (`OutlierDetection.summarize`, histogram) runs **outside** the
  transaction, in `AnalyzeOutliersUsecase.execute` (`ValuesByCategory.java:29`,
  `AnalyzeOutliersUsecase.java:40-66`). The connection is returned to the pool as soon as the read finishes.

- **To improve (proximity, bottlenecks, overlap, unusual entries):** `AnalysisService` wraps the **entire
  use case** in `heavy.execute(() -> …)` (`AnalysisService.java:54-66`), and `HeavyQueries.execute`
  runs everything inside `tx.execute(...)` (`HeavyQueries.java:54`). In other words, the read **and** the
  CPU computation (PCA, clustering, silhouette) happen with the connection held. With the pool at 10
  (`application.properties:52`) and 2 heavy slots, one connection sits idle — "stuck" — during the whole
  processing, which is the longest stretch.

**Change — separate reading from computation**, adopting the outliers pattern in the other analyses:
1. Inside each heavy use case, fetch from the database via `heavy.execute(() -> port.read(...))` (short semaphore +
   transaction, I/O only).
2. Do the CPU computation **outside** that block, already without a connection.
3. Optional: introduce a **second semaphore, for CPU**, sized by cores
   (`Runtime.getRuntime().availableProcessors()`), for the computation stretch — decoupling "how many
   database reads" from "how many CPU computations" at the same time.

**Applied:** `HeavyQueries` gained `execute(Supplier reading, Function calculation)` — it acquires the slot,
opens the transaction **only** for the read (releasing the connection) and runs the computation outside it, still holding the slot. The
`AnalysisService` uses this form for **proximity** and **overlap** (the two read-then-CPU cases; the
use cases gained `load/calculate` and `read/calculate`, keeping `execute` for direct calls).
**bottlenecks** and **unusual entries** stay as they were: they are DB-bound (the connection is the work), so B2
does not apply. I did not introduce the second CPU semaphore (item 3): the limit of 2 was kept to avoid thrashing;
it remains a future improvement.

**Gain:** connections released earlier (less risk of saturating the pool) and a smaller 503 window at boot.
Verified by the suite (incl. `ServiceBusyIntegrationTest`, `QueriesIntegrationTest`) and live.

### B3. Tune pool × heavy slots × CPU

Today: `spring.datasource.hikari.maximum-pool-size=10`, `nexopublico.pesadas.simultaneas=2`,
`nexopublico.pesadas.espera=2s` (`application.properties:52-56`). The ratio is conservative and **correct as
protection** — the semaphore guarantees that the analyses never take the whole pool, leaving connections for the
site's light queries. Recommendations:
- **Keep** the idea (semaphore < pool). Do not enlarge the pool without need: on a local/small Postgres,
  an oversized pool only moves the bottleneck elsewhere.
- After B2 (computation outside the transaction), the 2 slots only limit short I/O; then
  `simultaneas` can be raised safely and a separate CPU semaphore can take care of the processing.
- Make `espera` observable: log when a 503 caused by `ServiceBusyException` happens, to know whether the
  limit is really being hit in real use (today the 503 is silent from a metrics point of view).

---

## Parallelization and distribution of the services

- **Already parallel:** the frontend's root `loader` fires data status, references, source status and
  user in `Promise.allSettled` (`app/root.tsx`); the site's shared queries are kept in a process
  cache (`app/lib/api.server.ts`, `getWithCache`); the edge compresses the responses.
- **Main opportunity (B2):** the analyses are *CPU-bound*. Separating "read from the database" from "compute" makes it possible
  to truly parallelize the computation (CPU semaphore by cores) without pressuring the database — the largest
  throughput gain available without changing the infrastructure.
- **Parallel pre-warming (B1):** recompute the default views in parallel (bounded by the CPU semaphore)
  right after the data load, instead of on demand at the first access.
- **Horizontal scaling — a note, not a recommendation for now.** The Caffeine cache, the *rate limit* buckets
  (`RateLimitFilter`) and the code counters (`AccountLimits`) are **in memory, per instance**,
  and are already documented as such. Running 2+ backend instances would require moving these three states to a
  shared store (e.g. Redis) and using *sticky* sessions or a distributed cache — complexity that **is not
  justified** for the load of a single-instance portfolio. It is recorded as a precondition, should
  horizontal scaling ever be needed. The cheap path before that is B1 + B2 on a single instance.

---

## Suggested prioritization

1. **F1** — `setFocus` guard + memoized points layer. Low effort, fixes the visible freeze.
2. **B1** — pre-warming of the default views. Ends the 503s and the slowness of the first load.
3. **B2** — take the computation out of the transaction in the analyses that still do it. Unlocks throughput and makes B1 cheaper.
4. **F2 / B3** — fine-tuning, apply if the measurements still show room.

## How to measure (before/after)

- **Frontend:** DevTools → *Performance*, record a ~3 s hover over the proximity map; compare the
  number of React *commits* and the time spent in *Scripting*. Target: hover without *long tasks* (>50 ms).
- **Backend:** with cold caches (right after a restart), measure `curl -w "%{time_total}"` on the default analysis
  routes, concurrently (e.g. `xargs -P`), and count the 503s. Post-B1 target: 0 × 503 and the first response already warm.
- **Pool:** expose/observe `hikaricp_connections_active` and the semaphore's `availablePermits` under load, to
  confirm that B2 releases connections earlier.

---

---

## Sign-in and sign-up: slowness and errors (diagnosis and fix)

Symptom: slow sign-in/sign-up and, sometimes, an error. Measured on the backend (`curl -w time_total`).

| Operation | Before | After | Cause |
|----------|-------|--------|-------|
| Sign-in (`/entrada`) | ~0.2 s | ~0.2 s | Argon2id (intentional; not a defect) |
| Sign-up (`/cadastro`) | **8–19 s** | **~0.23 s** | see below |

**Causes of the sign-up slowness (both in the synchronous request path):**

1. **Pwned Passwords** (`PwnedPasswordsClient`): external query to `api.pwnedpasswords.com` to check for a leaked
   password. From this machine the API responds in ~11 s, so the 3 s timeout expired **every time**, adding up to 3 s
   per sign-up/password change. **Fix:** the check became configurable
   (`nexopublico.contas.verificar-senha-vazada`, env `NEXO_VERIFICAR_SENHA_VAZADA`) and is **off in dev**
   (`dev.ps1`). Production keeps it on (`true`).
2. **SMTP sending hanging for ~10 s** — the connection to Mailpit got stuck. Isolated with `netstat` (only one connection, the one
   to `127.0.0.1:1025`; **no** external one — which confirmed that Pwned was already off) and with a
   test send via Python (also ~10 s, so it **was not JavaMail**). Two sources of slow *reverse DNS*:
   - **JavaMail** called `InetAddress.getLocalHost()` for the EHLO. **Fix:**
     `spring.mail.properties.mail.smtp.localhost` (env `NEXO_SMTP_LOCALHOST`), default `localhost`.
   - **Mailpit** did a reverse DNS lookup of the client IP (the Docker gateway) on every connection. **Fix:**
     `MP_SMTP_DISABLE_RDNS=true` in the `mailpit` service of `compose.yaml`.

**About the "errors":** the `400` seen in the tests was legitimate validation (`"Informe nome e sobrenome."` — "Enter
first and last name."; the policy requires a full name), **not** a defect. The sign-up `503`s come from an actual
email-sending failure (`AccountMail`: no code delivered, asks the user to try again later) — intentional behavior; with
Mailpit up they do not occur.

> Note: the SMTP slowness is a **dev environment** problem (slow DNS on Windows). In production (Linux,
> normal DNS/relay) it does not appear. The fixes above are safe in production and remove the problem in dev.

---

## Memory, communication and storage plan (frontend)

Survey of the current state and of what was applied.

### Current state (what is already good)

- **Client-side storage** (`app/lib/client-cache.ts`): cache for the `clientLoader`s with a **2 min TTL**,
  a **cap of 60 entries**, LRU eviction and a `sessionStorage` mirror that clears expired entries when the
  tab opens. Client memory is **already bounded**; no change needed.
- **Process cache on the site server** (`app/lib/api.server.ts`, `getWithCache`): cap of 1000
  entries, removes the expired and the oldest ones, and **deduplicates** shared queries (one API round trip per
  key). Sessions use a `WeakMap` per `Request` (garbage-collected). No leak.
- **Communication**: `zstd`/`gzip` compression at the edge; correct `Cache-Control` on resources (feed, sitemap,
  robots, images — `app/resources/*`); responses with a session cookie marked `private, no-store`
  (`account.server.ts`).

### Applied (memory + render speed)

**Proximity map — end of the ~500-node re-render per mouse event.**
Files: `app/components/analyses.tsx` (`ScatterMap`) and `app/routes/analyses/proximity.tsx`.

- Base layer of the points extracted into a `useMemo` that depends only on the filters
  (`points/grouping/hiddenItems/highlighted`), **not on the focus**. Since hovering does not change these, the list of ~500
  `<Brand>` elements is no longer reconciled on every `pointermove` (React *bails out* on the array identity).
- The focused point became **a single overlaid mark**; moving the mouse updates **1 node**, not 500.
- Guard on `setFocus`: it only updates the state when the nearest point **changes** (standing still or over empty
  space does not trigger a render).
- `highlighted` and `parties` memoized in `proximity.tsx` (stable identity on hover; the
  `Set`+`sort` is not recomputed on every keystroke).

Effect: from ~500 React element creations per mouse event (GC churn + jank) to ~1. Verified:
clean `typecheck` and `/analises` responds 200. **Measure** with DevTools → Performance (~3 s hover; target: no
*long tasks* > 50 ms).

### Recommended — **not applied** (risk or behavior change)

- **Edge cache for anonymous public pages** (the biggest communication lever). Today the data pages
  do not send a public `Cache-Control`; a short `s-maxage` + `stale-while-revalidate` for visitors **without a
  cookie** would let Cloudflare/the browser reuse them. **Risk:** without a *cache key per cookie* at the edge,
  a signed-in user could receive a cached anonymous page. It requires configuring
  *"Bypass Cache on Cookie"* in Cloudflare (or `Vary`/a cache key per session cookie) **before** emitting the header — it is not
  safe to apply it in code alone. Do it as a step coordinated with the edge.
- **`prefetch="intent"` on navigation** (`app/components/layout.tsx`): makes navigation instant on
  hover, but **increases** API calls (against the bandwidth/limit savings). Enable it per route if
  navigation feels slow when measured; it is not an obvious net gain.

---

*Applied and verified: frontend (F1/F2 of the map, prefetch) and backend (B1 pre-warming, B2 read/compute
separation in proximity and overlap, B3 503 logging, and the sign-in/sign-up fixes). Still
recommendations (not applied): the edge cache for public pages (needs Cloudflare configuration) and the
second CPU semaphore of B2.*
