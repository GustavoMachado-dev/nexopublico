# NexoPúblico — circulation and visibility

Seven features that let the content leave the site (shared links, citations, search engines, downloaded datasets,
embedded charts and feeds) and a measurement of whether that happens. Layers and names follow
[`arquitetura.md`](arquitetura.md); this document records what each feature does, where it lives and why it was built
that way.

---

## 0. Summary

| Id | Feature | Where |
|---|---|---|
| F0 | Visit origins and file accesses | `/sobre` ("Origem das visitas"), `/api/sobre/visitas` |
| F1 | Share preview (Open Graph image and tags) | `/imagens/:tipo/:id.png`, `PageMeta` |
| F2 | How to cite and permalink | "Como citar esta página" on 20 pages |
| F3 | Sitemap and indexing | `/robots.txt`, `/sitemap.xml`, `/sitemaps/*` |
| F4 | Downloadable datasets | `/dados`, `/api/dados` |
| F5 | Embeddable charts | `/incorporar/*` |
| F6 | Atom feeds | `/feeds/*` |

---

## 1. Scope and criteria

### 1.1 Goal

Make every page shareable, citable and indexable, offer complete datasets without crawling the API, and measure where
visitors come from, without adding servers or third-party trackers.

### 1.2 Out of scope

- User accounts, email alerts or push notifications here: they require storing personal data. Accounts exist as a
  separate, optional feature ([`spec-contas-ia-infra.md`](spec-contas-ia-infra.md)).
- Rankings or "who spends the most" highlights in previews, feeds or images.
- Third-party analytics (Google Analytics and similar): counting stays on the project's own server, without cookies.
- Historical versions of the data: the database keeps only the current state of each dataset (see F2).

### 1.3 Criteria for every feature

1. **Scientific tone.** Every number published outside the site (image, feed, citation, dataset) carries unit, period,
   source and data-load date. No evaluative adjectives.
2. **The database is the source.** No feature calls the Chamber; images, feeds and sitemaps read the project's API.
3. **Cost bounded by construction.** Every cache key that comes from a URL is validated against a finite set (existing
   ids, legislative terms and years in the database), and every expensive process has a concurrency cap.
4. **Works without JavaScript** wherever there is an interface (citation, embedding, feed links).
5. **Personal data.** A supplier identified by CPF (a natural person) does not go into sitemaps, previews or feeds, and
   the CPF is masked in the downloadable datasets (decision D-4).

---

## 2. Cross-cutting pieces

### 2.1 Public site URL: `NEXO_SITE_URL`

Previews, sitemaps, feeds and citations need absolute URLs. `NEXO_SITE_URL` is read in
`frontend/app/lib/config.server.ts` as `config.siteUrl`. Without it, the server logs `config.site_url_missing` at
startup, `PageMeta` omits the canonical URL and the preview tags, and the sitemaps and feeds respond 404. The request's
`Host` header is never used: the client controls it.

### 2.2 Resource routes: `app/resources/`

`app/routes/` holds only pages. Routes that return a file (only a `loader`, no component) live in
`frontend/app/resources/` and are registered in `app/routes.ts` like the pages: `robots.ts`, `sitemap.ts`, `image.ts`,
`feed.ts` (and, outside this document, `visit.ts` and the account resources).

### 2.3 Visit counting excludes resource routes

The root middleware also runs for resource routes. `frontend/app/lib/visits.server.ts` counts only `GET` responses with
status 200 that are documents (`Content-Type: text/html`) or navigations (path ending in `.data`), and never prefetches.
Otherwise every preview image fetched by a messaging app would count as a page view. Resource routes are counted
separately as file accesses (F0); the per-visitor page limit (`lib/rate-limit.server.ts`) still applies to them.

With the edge cache on (`NEXO_CACHE_BORDA`), pages served by Cloudflare never reach the server, so the page reports the
view itself (`components/visit-beacon.tsx` → `POST /visita` → the same `notifyVisit`), with its own same-origin check
and rate limit.

### 2.4 Permalink: effective parameters

Several pages have defaults that change over time (`/deputados/220593` shows the current legislative term, `/gastos`
the current year), so a link without parameters cited today shows other content next year.

- **Permalink** = path + every parameter that defines the content, **with defaults resolved**, in alphabetical order
  (e.g. `/deputados/220593?legislatura=57`). Used in citations (F2), embeds (F5) and preview images (F1).
- The API responses return the effective value (`perfil.legislatura`, `panorama.ano`, `periodo.ano`); each page passes
  it on, and no page recalculates a default.
- Pure function `permalink(siteUrl, path, current, effective)` in `frontend/app/lib/permalink.ts`, tested in
  `permalink.test.ts`.

### 2.5 Page metadata: `PageMeta`

Every page uses `PageMeta` (`frontend/app/components/sharing.tsx`) instead of writing `<title>` and `<meta>` tags: title
(suffixed "— NexoPúblico"), description, canonical URL, `robots`, Open Graph and X card, and the feed `alternate` link.

```tsx
<PageMeta
  title="Fulano (PL-SP) — 57ª legislatura"
  description="Gasto da cota de R$ 1.234.567 na 57ª legislatura… Dados da Câmara dos Deputados."
  image={previewImage("deputados", 220593, preview, { legislatura: 57 })}
  feed={{ path: "/feeds/deputados/220593.xml", title: "Votos e proposições de Fulano" }}
/>
```

`index={false}` emits `noindex` and drops the preview: `/busca`, page not found, error pages, suppliers with a CPF,
`/incorporar/*`, and the account and panel pages.

---

## 3. F0 — Visit origins and file accesses

### 3.1 What it measures

| Measure | Unit | Definition |
|---|---|---|
| Visits by origin | visit (a distinct browser in one day) | A visit whose **first page of the day** arrived with a `Referer` from another domain. The origin is the `Referer` host, lowercased, without `www.` and port. Without a usable `Referer`, the origin is "direct or unknown". |
| Embedded visits by origin | visit | Same, for `/incorporar/*` pages (F5): the origin is the site that embedded the chart. |
| File accesses | request | Preview images and sitemaps by platform (inferred from the User-Agent); feed reads by feed; dataset downloads by dataset. |

Limitations, stated on `/sobre`: the `Referer` is often missing (messaging apps, email clients, privacy settings), so
"direct or unknown" does not mean "typed the address"; the `Referer` can be forged; previews count platform bots, not
people, and a platform may fetch an image once for everyone who sees the link.

### 3.2 Backend

Migration `V7__origem_das_visitas.sql` creates `leitura.origens_dia (dia, tipo, origem, visitas)` and
`leitura.acessos_arquivo_dia (dia, tipo, detalhe, requisicoes)`. No IP is stored.

| Layer | Element | Responsibility |
|---|---|---|
| `core/rule` | `VisitOrigin.from(referer)` | Normalized host, or `""` when missing, not http(s), an IP literal or not a domain name. |
| `core/rule` | `PreviewPlatform.from(userAgent)` | `whatsapp`, `telegram`, `discord`, `slack`, `linkedin`, `x`, `bluesky`, `facebook`, `google`, `bing` or `outra`, by fixed patterns. |
| `core/rule` | `FileAccess` | The finite set of kinds (`imagem`, `sitemap`, `feed`; `download` is recorded by the backend itself) and details. |
| `application/usecases/cases/visits` | `RecordVisitUsecase`, `RecordFileAccessUsecase`, `QueryOriginsUsecase` | Record the origin on a new visit; record an access; publish the last 30 days. |
| `repository/adapter` | `VisitAdapter`, `FileAccessAdapter` | `INSERT … ON CONFLICT DO UPDATE` counters. |
| `presentation/api` | `InternalApi` | `POST /interno/visitas` (with `referer` and `tipo`) and `POST /interno/acessos` (`tipo`, `detalhe`, `userAgent`). |

**Cardinality cap.** The host comes from the client: without a cap, a loop with random `Referer` values would create one
row per request. Up to 500 distinct origins per day and kind (`RecordVisitUsecase.ORIGINS_CAP_PER_DAY`); above that, the
visit counts under `*`.

**Publication threshold.** `/api/sobre/visitas` (field `origens`) names an origin only with 5 or more visits in 30 days
(`QueryOriginsUsecase.MIN_PER_ORIGIN`, decision D-5), so internal or low-traffic domains (an intranet, for example) are
not exposed. The database keeps every origin within the cap.

### 3.3 Frontend

- `lib/visits.server.ts` sends the `Referer` only when its host differs from the site's (cut at 2048 characters), and
  `tipo = incorporado` on `/incorporar/*` paths (the middleware does not know the route's `handle`). Normalization is
  the backend's (`VisitOrigin`), so the rule lives in one place.
- `lib/accesses.server.ts` (`recordAccess`) is called by the resource routes without waiting; it sends only the kind,
  the feed and the User-Agent.
- `/sobre` shows the section "Origem das visitas" (`components/visits.tsx`) with the definitions and limitations
  above.

Tests: `VisitOriginTest`, `PreviewPlatformTest`, `VisitsIntegrationTest` (first page of the day only, cap of 500,
threshold of 5).

---

## 4. F1 — Share preview

### 4.1 Behavior

A link pasted into WhatsApp, Telegram, X, Bluesky, LinkedIn, Facebook, Slack or Discord shows a card with a title, a
one-sentence description and a 1200×630 image with the page's numbers, the source and the data-load date. The image
and the description say the same thing; every number has a period and a reference.

Types: `deputados`, `votacoes`, `proposicoes`, `partidos`, `frentes`, `orgaos`, `fornecedores` (CNPJ only) and `secao`
(listings, analyses, About). A supplier with a CPF gets no preview and its page is `noindex` (D-4). The deputy's photo
is not used: fetching it would mean calling another server during rendering, with no control over time or content.

### 4.2 Image generation

**Decision:** a JSX template converted to SVG by `satori` and rasterized to PNG by `@resvg/resvg-wasm`.

| Alternative | Reason for not using it |
|---|---|
| Fixed image per section | Does not show the page's content, which is the point. |
| SVG as `og:image` | WhatsApp, X, LinkedIn and Facebook do not accept SVG. |
| Hand-built SVG + rasterizer | Line wrapping of long names and summaries would have to be written and tested; `satori` lays out with flexbox. |
| Headless browser | Hundreds of MB in the image and one browser process per render. |
| `@resvg/resvg-js` (native) | One binary per platform (the image is `node:24-alpine`, musl); the WASM build runs anywhere, at a CPU cost the cache absorbs. |

Fonts: IBM Plex Sans 400 and 700 from `@fontsource/ibm-plex-sans` (WOFF, OFL), read once per process with the WASM file.
`satori` is pinned at 0.33.5 and `fflate` is overridden to 0.7.5 (GHSA-px8p-9vwx-vf98) in `frontend/package.json`.

| File | Content |
|---|---|
| `app/resources/image.ts` | Route `imagens/:tipo/:arquivo` (`{id}.png`). Validates type, id and parameters (`legislatura` for deputies and parties, `ano` for bodies and suppliers) against the database; otherwise 404. |
| `app/lib/image.server.tsx` | Templates, font and WASM loading, rendering, cache and concurrency cap. |
| `app/server/sharing.server.ts` | Data for each type through `backend.getShared`: the platform's bot is not a visitor and must not spend anyone's API quota. |
| `app/lib/sharing.ts` | Text of each preview (description, data lines), unit-tested in `sharing.test.ts`. |

**Cost.** In-memory cache of the last 300 images, keyed by type, id, parameters and the date of the latest data load,
so a new load invalidates old images without an explicit purge. At most 2 renders at a time; a request that waits more
than 2 s gets 503 with `Retry-After: 5` (the pattern of `HeavyQueries` in the backend). Responses carry
`Cache-Control: public, max-age=3600, s-maxage=86400` and an `ETag` derived from the key (304 on `If-None-Match`), so
Cloudflare and each platform keep the image and the server renders only on first fetch.

### 4.3 Tags

`PageMeta` emits `description`, `canonical`, `og:site_name`, `og:locale` (`pt_BR`), `og:type`, `og:title`,
`og:description`, `og:url`, `og:image` (with width, height and alt) and `twitter:card = summary_large_image`.

`canonical` and `og:url` are **without parameters**, because `robots.txt` excludes `/*?` and a canonical URL with
parameters would point to a non-crawlable URL. The image URL, on the other hand, carries the effective parameters:
whoever shares the 56th legislative term sees the image of the 56th.

---

## 5. F2 — How to cite and permalink

### 5.1 Behavior

A collapsible section "Como citar esta página" (`<details>`, no JavaScript needed) at the end of 20 pages (detail
pages, deputy tabs, analyses, spending, parties, comparison, `/dados`):

1. the **permalink** (2.4), with a copy button;
2. the **citation** in ABNT (NBR 6023:2018, online document), APA 7 and BibTeX, each with a copy button, and a `.bib`
   download;
3. the **data origin**: for each Chamber file the page uses, the dataset, year, file URL, data-load date and SHA-256 of
   the loaded file;
4. a permanent **limitation**: NexoPúblico keeps only the latest version of each dataset; if the Chamber corrects a
   value, the page and the hash change, so reproducing a result requires keeping the hash and the Chamber's file.

Search listings (voting events, proposals, bodies, agenda, fronts, deputies) have no citation: their default period
is applied by the API and does not come back in the response, so the permalink could not pin it.

### 5.2 Implementation

- Backend: `/api/sobre/dados` returns, for each latest data load, `cargaId`, `origem` (file or API URL) and `sha256`
  (hex; null for API loads), read from `controle.carga` (`ReferencesQueryAdapter`). Covered by
  `QueriesIntegrationTest`.
- Frontend: `lib/citation.ts` has the pure functions `abnt`, `apa`, `bibtex` (with BibTeX escaping) and the selection of
  the loads a page uses; `components/citation.tsx` (`HowToCite`) receives the resources and years from each page. The
  access date is the server's date in Brasília time. Author: NexoPúblico, with Gustavo Machado as the responsible person
  (D-3). Tests: `citation.test.ts`, `permalink.test.ts`.

---

## 6. F3 — Sitemap and indexing

### 6.1 Behavior

`/sitemap.xml` is a sitemap index (sitemaps.org 0.9). `/sitemaps/paginas.xml` lists the fixed pages and
`/sitemaps/{tipo}-{n}.xml` the detail pages, 10,000 URLs per file (the protocol allows 50,000; the smaller size bounds
memory per request). No `changefreq` or `priority`, which Google states it ignores. `/robots.txt` points to the index and
excludes `/api/`, `/busca`, `/painel` and `/*?`.

| Kind | Included | `lastmod` |
|---|---|---|
| Deputies | with a computed summary (a mandate in a loaded year) | completion of the data load in the row's `carga_id` |
| Proposals, voting events | all in the database | same |
| Parties, parliamentary fronts | of the legislative terms with computed summaries | same |
| Legislative bodies | with members or events in the database | same |
| Suppliers | CNPJ only (14 digits), with expenses in the database | latest expense load in which they appear |

### 6.2 Implementation

The public API paginates at 50 items, which would mean thousands of calls per sitemap. Hence an **internal** endpoint
(`@Hidden`, `INTERNO` credential) with pages of 10,000:

```
GET /interno/indice                     → kinds, totals and last update
GET /interno/indice/{tipo}?pagina=1     → ids and last update, in id order
```

Backend: `IndexKind`, `IndexQueries`, `IndexQueryPort`, `IndexQueryAdapter` (the inclusion criteria above, in its
Javadoc; `OFFSET` over the primary key is enough for a few dozen pages), `ListIndexUsecase`, `ReferencesService`
(caches `indice` and `indice-pagina`, cleared at the end of data loads). Test: `IndexIntegrationTest`.

Frontend: `resources/robots.ts`, `resources/sitemap.ts` (`application/xml`, `Cache-Control: public, max-age=21600`;
503 with `Retry-After: 60` when the index is unavailable) and `lib/xml.ts` (escaping, shared with F6).

---

## 7. F4 — Downloadable datasets

### 7.1 Behavior

`/dados` lists six datasets, one gzip-compressed CSV per year, with rows, size, SHA-256, generation date and source data
loads, plus a data dictionary for each dataset on the page and in `datapackage.json` (Frictionless Data Package). The
page also emits `schema.org/Dataset` JSON-LD for dataset search engines.

| Dataset | Granularity | Source |
|---|---|---|
| `metricas-deputados` | deputy × year: spending and the **numerators and denominators** of attendance, party loyalty, government alignment and meeting attendance; proposals introduced and enacted | `leitura.resumo_deputado` |
| `despesas` | allowance entry (CPF masked, D-4) | `core.despesa_*` |
| `votacoes` | voting event | `core.votacao` |
| `votos` | roll-call vote, with party and state on the date | `core.voto_*` |
| `orientacoes` | guidance as published by the Chamber, per caucus | `votacoes_orientacoes` |
| `proposicoes` | legislative proposal, by year of introduction | `core.proposicao` and child tables |

`metricas-deputados` exists only here; the others reorganize what the Chamber publishes, with keys resolved across files.
Publishing numerators and denominators lets anyone redo the metrics with another criterion. Party guidance is a separate
dataset, not a column of `votos`, because the Chamber publishes guidance per caucus and parties in a bloc follow the
bloc's. `despesas` has no entry identifier: the internal id changes on every reload of the year.

**Format:** CSV RFC 4180, UTF-8 without BOM, comma separator, decimal point, ISO 8601 dates, amounts in reais with two
decimals, empty = missing. **Text is not altered** (D-7): the formula protection used in the site's table CSVs (an
apostrophe before `= + - @`) would change the data, so the dictionary warns that text fields may start with these
characters.

### 7.2 Generation

Inside the data-load lock, `SynchronizationService` calls `DatasetExportService` after a step that finished as
`CONCLUIDA` (not `SEM_MUDANCAS`): a year or a group of it (proposals, events, voting events) regenerates every
dataset, `loadExpenses` regenerates `despesas` and `metricas-deputados`, `recalculateSummaries` only
`metricas-deputados`. It also runs on demand (`POST /admin/exportacoes/{ano}`) and when the repair finds a missing file.
A failed export is logged and does not undo the data load; the previous file stays published.

```mermaid
sequenceDiagram
    autonumber
    participant U as GenerateDatasetExportsUsecase
    participant A as ExportStoragePort (disk)
    participant E as DatasetExportPort (database)
    participant R as DatasetExportRecordPort
    participant DB as Postgres

    loop each dataset
        U->>A: created(dataset, year): temporary file
        U->>E: write(dataset, year, gzip output + SHA-256)
        E->>DB: COPY (SELECT …) TO STDOUT WITH (FORMAT csv, HEADER)
        U->>A: publish(writing, sha256): atomic rename
        U->>R: register(export: rows, bytes, sha256, source loads)
        U->>A: deletePrevious(dataset, year, current)
    end
```

- `ExportDataset` (enum) names each dataset and its source resources; the query and the dictionary live in
  `backend/src/main/resources/exportacao/{dataset}.sql` and `.json`.
- `DatasetExportPort` lives in `core` and knows nothing about PostgreSQL; `COPY` via `PGConnection.getCopyAPI()` is a
  detail of `DatasetExportAdapter`, as in ingestion.
- `DiskExportStorage` writes to `nexopublico.exportacao.diretorio` (`NEXO_DIRETORIO_EXPORTACAO`) as
  `{dataset}-{year}-{first 12 hex of the SHA-256}.csv.gz`, so a download in progress keeps reading the old file.
- `controle.exportacao` (migration `V8__exportacoes.sql`) records each file; a partial unique index keeps one current
  row per dataset and year.

### 7.3 HTTP

`DataApi` (`@Tag "Base para download"`), documented in the OpenAPI page:

```
GET /api/dados                                  catalog: license, source, datasets, files per year and their source loads
GET /api/dados/{conjunto}/{ano}.csv.gz          the file: ETag = SHA-256, Cache-Control public 1 h, Range (206), 304
GET /api/dados/{conjunto}/datapackage.json      Data Package: resources, Table Schema, sources, license (D-2)
```

Two constraints shape the file route:

1. `CacheHttpFilter` buffers the whole body to compute an ETag; a file of tens of MB cannot go through it, so
   `/api/dados/*/*.csv.gz` is excluded and the controller serves the file from disk with the known SHA-256 as ETag.
2. Download quota: `DownloadsPerClient`, 15 file downloads per client per hour (IP, IPv6 by /64, or the personal API key
   when one is sent), 429 with `limite: "cota"`. Without it, the general limit (120 requests per minute) would let one IP
   transfer gigabytes per minute. Only a request that starts at byte zero uses the quota and counts as a download.

Test: `DatasetExportIntegrationTest` (header, row count against the source, SHA-256, ETag, Range and 304).

---

## 8. F5 — Embeddable charts

### 8.1 Behavior

Pages with these charts show an "Incorporar" control (`<details>`, `components/embed.tsx`) with the `<iframe>` code
built from the permalink and a preview. The embedded page shows title, period, chart, caveat, "Fonte: Câmara dos
Deputados · NexoPúblico · dados de dd/mm/aaaa" and a link to the full page.

| Embed | URL | Chart |
|---|---|---|
| A deputy's allowance spending by category in a year | `/incorporar/deputados/:id/gastos?ano=` | `HorizontalBars` |
| Scoreboard of a roll-call voting event | `/incorporar/votacoes/:id` | `VotingScoreboard` |
| The Chamber's monthly allowance series in a year (by reference month) | `/incorporar/gastos?ano=` | `MonthlyColumns` |

Optional `tema=claro|escuro`; the default follows the reader's system theme.

### 8.2 Implementation

- The embeds are pages, so they live in `app/routes/embed/`. `layout.tsx` exports `handle = { frame: false }`, and the
  root layout then skips header, footer, source notice and progress bar.
- Data only through `backend.getShared` (10 min TTL): readers of a news article do not spend their own API quota. Keys
  are bounded by validation (existing id, year in the database). The shared cache holds at most 1000 entries, because
  images, feeds and embeds key it with ids from the URL.
- Charts are SVG rendered on the server. With JavaScript, the page sends its height to the host via
  `postMessage({ tipo: "nexopublico:altura", altura })`; the offered snippet includes the optional listener, which checks
  the message origin. Without it, the iframe's fixed height applies.
- Visits count with `tipo = incorporado` (F0).

### 8.3 Caddy

Every other response has `frame-ancestors 'none'`. `backend/implantacao/Caddyfile` applies a separate CSP to
`/incorporar/*` with `frame-ancestors *` (D-6) and `form-action 'none'`, and the general policy to
`not path /incorporar/*`, so the order of the `header` directives cannot decide which one wins. The clickjacking risk is
low: the embedded pages only read public data, with no session and no action with side effects.

---

## 9. F6 — Atom feeds

| Feed | URL | Entries |
|---|---|---|
| Plenary voting events | `/feeds/votacoes.xml` | 50 most recent with `orgao=PLEN` in the last year of data |
| Deputy | `/feeds/deputados/:id.xml` | 50 most recent among the deputy's votes and authored proposals |
| Topic | `/feeds/temas/:tema.xml` | 50 most recent proposals on the topic (`ordenarPor=apresentacao`) |

Atom 1.0 (RFC 4287) rather than RSS 2.0: RFC 3339 dates, a mandatory id per entry and typed content. The voting feed
asks for the last year explicitly, because the listing's default of 90 days would leave it empty during recesses.

- Ids are `tag:` URIs (RFC 4151) with a fixed date in `lib/atom.ts` (`tag:{domain},2026-11-01:votacao/{id}`): an entry's
  id never changes.
- Chamber dates and times without a time zone are treated as Brasília time.
- Entry text states facts in the tone of the pages; each entry links to its page, the feed links to itself.
- `resources/feed.ts` validates `id` and `tema` (otherwise 404); `server/feeds.server.ts` reads through
  `backend.getShared` (15 min TTL). Response: `application/atom+xml`, `Cache-Control: public, max-age=900`, `ETag` and 304,
  since feed readers poll. `PageMeta feed={…}` announces each feed, and `FeedLink` shows "Acompanhar (Atom)".
- No backend change: the listings already filter by `orgao`, `tema` and `ordenarPor`. Test: `atom.test.ts`.

---

## 10. Decisions

| Id | Decision | Choice |
|---|---|---|
| D-1 | Public domain (`NEXO_SITE_URL`) | `https://nexopublico.app.br` |
| D-2 | License of the derived data (F4) and of the images (F1) | CC BY 4.0, citing the Chamber of Deputies as the source |
| D-3 | Author in citations (F2) | NexoPúblico as institutional author and Gustavo Machado as the responsible person (`editor` in BibTeX) |
| D-4 | Supplier with CPF (F1, F3, F4) | Excluded from the sitemap, previews and feeds; CPF masked (`***.456.789-**`) in the downloadable datasets, name kept. The site pages stay as they are |
| D-5 | Visit origins on `/sobre` (F0) | Published only with 5 or more visits in 30 days |
| D-6 | Embedding by any site (F5) | `frame-ancestors *` |
| D-7 | Text in the dataset CSVs (F4) | Unaltered, with a warning in the data dictionary |

## 11. Risks and limitations

| Risk | Effect | Mitigation |
|---|---|---|
| Image rendering (WASM) slower than expected | 503 on previews at peaks | Three cache levels (process, Cloudflare, platform); concurrency cap |
| Similar content across deputy tabs | Partial indexing | Canonical URL per page; distinct titles and descriptions per tab |
| Datasets republished without attribution | Loss of credit | License with attribution (D-2), ready-made citation, SHA-256 for verification |
| Forged `Referer` inflates an origin | Distorted F0 measure | Only each browser's first page of the day; cap of 500 origins; publication threshold |
| Data corrected by the Chamber after a citation | The citation points to a changed value | File hash in the citation and the explicit warning (5.1) |
| Export volume grows every year | Disk | One file per dataset and year; previous versions deleted |

## 12. Measurements

Local stack on 2026-10-21 (laptop, Postgres and backend in Docker, only 2025 loaded, no Cloudflare):

| Feature | Measurement |
|---|---|
| F1 | Rendering without cache: median 0.16 s, p95 0.18 s over 30 deputies; PNG of about 124 KB |
| F3 | 144,569 URLs in 21 files; up to 0.55 s per index call |
| F4 | One year generated in 3.3 s; 11 MB across the six files |

Cloudflare, search-engine and external-check steps are in [`implantacao/README.md`](../implantacao/README.md).
