# NexoPúblico — specification: circulation and visibility

This document specifies seven features that make NexoPúblico's content circulate outside the site
(shared links, citations, search engines, downloaded datasets, embedded charts and feeds) and a measurement
that shows whether this actually happens. It follows [`arquitetura.md`](arquitetura.md): layers, names and the
endpoint checklist apply here without exception. Where this specification needs a new convention, it is declared
in section 2 and goes into `arquitetura.md` together with the code.

Status: approved on 2026-10-21, with the decisions in section 11. Implemented on 2026-10-21; results, measurements and deviations in section 13.

---

## 0. Summary

| Id | Feature | For site users | For the project's visibility | Effort |
|---|---|---|---|---|
| F0 | Visit origins and file accesses | Transparency about the site itself (About page) | Measures the effect of F1 to F6 | M |
| F1 | Share preview (Open Graph) | The link shows the content before it is opened | Every posted link becomes a card with the project's name | M |
| F2 | How to cite and permalink | Citation with source, data-load date and hash of the source file | Citations in news articles and academic work | S |
| F3 | Sitemap and indexing | The page shows up in search engines | Organic traffic | M |
| F4 | Downloadable dataset | Complete CSV datasets with a data dictionary | Indexing in dataset search engines and academic reuse | L |
| F5 | Embeddable charts | News articles and blogs show the chart with current data | Every embed shows the project as the source | M |
| F6 | Atom feeds | Follow voting events, deputies and topics without coming back to the site | Feed readers and automatic republishing | M |

Effort: **S** up to 1 day of work; **M** 2 to 4 days; **L** 5 days or more. Estimates, not measurements.

Recommended order (section 10): common base and F0 → F1, F2 and F3 → F4 → F5 and F6.

---

## 1. Goal, scope and criteria

### 1.1 Goal

Today, NexoPúblico's content is seen only by people who open the site. There is no preview when a link is shared
(no page has `og:*`), there is no `sitemap.xml`, there is no structured way to cite a page, and there is
no way to obtain a complete dataset without crawling the API. There is also no way to know where visitors come from.

### 1.2 Out of scope

- User accounts, email alerts or push notifications (they would require storing personal data).
- Rankings or "who spends the most" highlights in previews, feeds or images.
- Third-party tools to measure access (Google Analytics and similar): counting stays on the
  project's own server, without cookies (see V6).
- Historical versions of the data: the database keeps only the current state of each dataset (limitation declared in F2).

### 1.3 Criteria that apply to every feature

1. **Scientific tone.** Every number published outside the site (image, feed, citation, dataset) carries unit,
   period, source and data-load date. No evaluative adjectives. Comparison, when there is one, is with the median,
   as on the pages.
2. **The database is the source.** No feature calls the Chamber. Images, feeds and sitemaps read the
   project's own API.
3. **Cost bounded by construction.** Every cache key that comes from a URL is validated against a
   finite set (existing ids, legislative terms and years in the database). Every expensive process has a concurrency cap.
4. **Works without JavaScript** wherever there is an interface (citation, embedding, feed links), like the filters.
5. **Personal data.** A supplier identified by CPF (individual taxpayer ID, i.e. a natural person; 214 of the 22,219
   suppliers in the local 2025 database) does not go into sitemaps, previews or feeds, and in the downloadable dataset the CPF is masked (decision D-4, section 11).

---

## 2. Cross-cutting decisions

### 2.1 Public site URL: `NEXO_SITE_URL`

Previews, sitemaps, feeds and citations need absolute URLs. Today the frontend only knows the public URL
of the API (`NEXO_API_PUBLICA_URL`).

- New variable `NEXO_SITE_URL` (`https://nexopub.gfmachado.dev.br`), read in
  `app/lib/config.server.ts` as `config.siteUrl`, without a trailing slash.
- In production, without the variable, the server logs a warning at startup (as it already does with
  `NEXO_CABECALHO_IP`) and the features that depend on it return 404 (`sitemap.xml`, feeds) or omit
  the tags (`og:*`). Never use the request's `Host` header: it is controlled by the client.
- The root loader passes `siteUrl` to the pages, as it already passes `publicApi`.

### 2.2 Routes that return files: `app/resources/`

The frontend rule is "`app/routes/` contains only pages". Images, XML and `robots.txt` are resource
routes (only a `loader`, no component) and therefore **do not** live in `app/routes/`:

```
app/
├── routes/      pages (component + loader)                 — unchanged
└── resources/   resource routes: return a file, no component
    ├── robots.ts          /robots.txt          (F3; replaces public/robots.txt)
    ├── sitemap.ts         /sitemap.xml and /sitemaps/:arquivo (F3)
    ├── image.ts           /imagens/:tipo/:id.png              (F1)
    └── feed.ts            /feeds/...                          (F6)
```

Registered in `app/routes.ts` like the pages. No file has a dot in its name; the dot appears only in the
URL path (`route("sitemap.xml", "resources/sitemap.ts")`).

### 2.3 Visit counting excludes resource routes

The root middleware (`root.tsx`) also runs for the routes in `app/resources/`. Today `countVisit` counts
any `GET` with a 200 that is not a prefetch. With F1, every image fetched by WhatsApp would count as a
page view.

New rule in `app/lib/visits.server.ts`: count only **document** responses (`Content-Type: text/html`) and
**navigation** responses (path ending in `.data`). Resource routes are measured separately (F0, "file
accesses"). The per-visitor page limit still applies to them: a burst of images or feeds from
the same IP is limited like a burst of pages.

### 2.4 Permalink: effective parameters

Several pages have default values that change over time: `/deputados/220593` shows the current legislative term,
`/gastos` shows the current year. A link without parameters, cited today, shows different content in 2027.

- **Permalink** = path + all parameters that define the content, **with defaults resolved**
  (e.g. `/deputados/220593?legislatura=57`), in alphabetical order. Used in citations (F2), embeds (F5) and
  in the preview (F1; not in `og:url`, see 4.4).
- The default value is resolved in different places (in the loader, like the year of `/gastos`, or in the backend, like the
  deputy's legislative term), but the responses already return the effective value (`perfil.legislatura`,
  `panorama.ano`, `periodo.ano`). Each page passes these values (`effective`) to the components that build the
  permalink; no page recalculates a default.
- Pure function `permalink(siteUrl, path, current, effective)` in `app/lib/permalink.ts`, with a
  test: URL parameters take precedence, effective values fill in the missing ones, empty ones are dropped, and the order is
  alphabetical.

### 2.5 Page metadata: one component, no loose `<title>`

Today 25 of the 31 files in `app/routes/` write `<title>` in JSX (React 19 moves it into `<head>`); the others do not define their own title. F1 and F3 add
description, canonical, Open Graph, `robots` and the feed `alternate`. To avoid repeating this block in 25
routes, a component replaces `<title>`:

```tsx
// app/components/sharing.tsx
<PageMeta
  title="Fulano (PL-SP) — 57ª legislatura"          // becomes "… — NexoPúblico" in <title>
  description="Gasto da cota de R$ 1.234.567 na 57ª legislatura até 19/10/2026 (mediana da Câmara: R$ 1.100.000). Dados da Câmara dos Deputados."
  image={{ path: "/imagens/deputados/220593.png", parameters: { legislatura: "57" }, alt: "…" }}
  index                                                  // false → <meta name="robots" content="noindex">
  feed={{ path: "/feeds/deputados/220593.xml", title: "Votos e proposições de Fulano" }}
/>
```

The replacement is mechanical and goes in its own commit, before F1 (section 10).

### 2.6 Measuring before and after

Each feature has a technical acceptance criterion and a usage measure defined in F0. The effect of a
feature can only be estimated by comparing periods, and the comparison is biased (seasonality of political
news, external promotion). Texts reporting results must state this.

---

## 3. F0 — Visit origins and file accesses

### 3.1 What it measures

| Measure | Unit | Definition |
|---|---|---|
| Visits by origin | visit (a distinct browser in one day, as in V6) | A visit whose **first page of the day** arrived with a `Referer` header from another domain. The origin is the host name of the `Referer`, without `www.` and without the port. Without a `Referer`, the origin is "direct or unknown". |
| Embedded visits by origin | visit | Same, but on `/incorporar/*` pages (F5): the origin is the site that embedded the chart. |
| Previews generated | request | Requests to `/imagens/*` (F1), by platform (User-Agent of the preview bot). |
| Feed reads | request | Requests to `/feeds/*` (F6) with a 200 or 304 response, by feed. |
| Sitemaps read | request | Requests to `/sitemap.xml` and `/sitemaps/*` (F3), by search engine. |
| Downloads | request | Requests for dataset files (F4) with a 200 or 206 response, by dataset. |

**Limitations, published together with the measures:**
- The `Referer` is frequently missing: apps (WhatsApp, Instagram, email clients) do not send it, and
  browsers and extensions may suppress it. "Direct or unknown" includes these cases and does not mean
  "typed the address".
- The `Referer` is sent by the client and can be forged.
- Previews count requests from the platforms' bots, not people. A platform may fetch the
  image once and keep it for everyone who saw the link.

### 3.2 Backend

**Migration `V7__origem_das_visitas.sql`** (header comment in the V6 format, with the units):

```sql
CREATE TABLE leitura.origens_dia (
    dia      date     NOT NULL,
    tipo     text     NOT NULL CHECK (tipo IN ('pagina', 'incorporado')),
    origem   text     NOT NULL,               -- host normalizado; '' = direta ou desconhecida; '*' = outras
    visitas  integer  NOT NULL DEFAULT 0,
    PRIMARY KEY (dia, tipo, origem)
);

CREATE TABLE leitura.acessos_arquivo_dia (
    dia         date     NOT NULL,
    tipo        text     NOT NULL CHECK (tipo IN ('imagem', 'feed', 'sitemap', 'download')),
    detalhe     text     NOT NULL,            -- plataforma, feed, buscador ou conjunto (valores finitos)
    requisicoes integer  NOT NULL DEFAULT 0,
    PRIMARY KEY (dia, tipo, detalhe)
);
```

**Cardinality cap.** The host comes from the client: without a cap, a loop with a random `Referer` would create one row
per request. Up to 500 distinct origins per day and kind; above that, the visit counts under `origem = '*'`.
The cap is applied in the `INSERT` (counting the day's rows), like the queue cap in `OnDemandQueueAdapter`.

**Layers:**

| Layer | Element | Responsibility |
|---|---|---|
| `core/rule` | `VisitOrigin.from(String referer)` | Extracts the host; lowercases it; removes `www.` and the port; validates the format (labels `[a-z0-9-]`, up to 253 characters); returns `""` when it is missing, not http(s), an IP literal or invalid. No Spring. The site's server only sends the Referer when it points to another site. |
| `core/rule` | `PreviewPlatform.from(String userAgent)` | `whatsapp`, `facebook`, `x`, `linkedin`, `telegram`, `slack`, `discord`, `bluesky`, `google`, `bing` or `outra` (other), by fixed User-Agent patterns (list in the code, with the reference for each pattern). |
| `core/port` | `VisitPort.recordOrigin(LocalDate day, String kind, String origin, int originsCap)` | New method. |
| `core/port` | `FileAccessPort.register(LocalDate day, String kind, String detail)` | New port. |
| `application/usecases/cases/visits` | `RecordVisitUsecase` | `Input` gains `origin` and `kind`. On `VISITA_NOVA`, calls `recordOrigin`. |
| `application/usecases/cases/visits` | `RecordFileAccessUsecase` | Validates `kind` and `detail` against the finite sets and records the access. |
| `application/usecases/cases/visits` | `QueryOriginsUsecase` | Last 30 days: visits by kind and origin (origins with fewer than 5 visits summed into `*`) and requests by kind and detail. `VisitsService.runQuery` returns `VisitsResultDTO` (counts + origins). |
| `repository/adapter` | `VisitAdapter`, `FileAccessAdapter` | `INSERT … ON CONFLICT DO UPDATE SET visitas = visitas + 1`. |
| `presentation/api` | `InternalApi` | `Visit` gains `@Size(max = 2048) String referer` and `@Pattern(regexp = "pagina\|incorporado") String kind` (JSON key `tipo`). New `POST /interno/acessos` with `{tipo, detalhe}` (always 204). |
| `presentation/response` | response of `/api/sobre/visitas` | New field `origens` with `inicio`, `fim`, `minimoPorOrigem`, `visitas` and `arquivos`. Existing fields unchanged. |

The threshold of 5 visits per origin for publication avoids exposing internal or low-traffic domains (for
example, a company's intranet). It applies only to what is published on `/sobre`; the database keeps all
origins within the cap.

### 3.3 Frontend

- `app/lib/visits.server.ts`: sends `referer` only when its host differs from the host of `NEXO_SITE_URL`
  (cut at 2048 characters), plus `tipo` (`incorporado` on the `/incorporar/*` paths, see F5; the middleware does not
  know the route's `handle`). Normalization belongs to the backend (`VisitOrigin`), so the rule lives in one place.
- `app/lib/accesses.server.ts`: `recordAccess(kind, detail)`, called by the routes in `app/resources/`
  after building the response, without waiting (`void … .catch(() => {})`), like `countVisit`.
- `/sobre`, section "Visitas ao site" (site visits): two new tables, "Origem das visitas (30 dias)" and "Acessos a
  arquivos (30 dias)", with the definitions and limitations of 3.1 in the section text. Reuses `Table` from
  `components/table.tsx`.

### 3.4 Tests and acceptance

- `VisitOriginTest`, `PreviewPlatformTest`: input/output tables, including an invalid
  `Referer`, an IP literal, IDN (`xn--`), the site's own host and a port.
- `VisitsIntegrationTest`: the first page of the day records the origin; the second, from another origin, does not; above
  500 origins in the day, the count goes to `*`; `/api/sobre/visitas` omits origins with fewer than 5 visits.
- Acceptance: on the local stack, a page opened from an external `Referer` shows up on `/sobre` (after the
  threshold), and an image requested with WhatsApp's User-Agent counts under "Previews generated", not under visits.

---

## 4. F1 — Share preview

### 4.1 Behavior

When the link of a NexoPúblico page is pasted into WhatsApp, Telegram, X, Bluesky, LinkedIn, Facebook, Slack or
Discord, a card appears with a title, a one-sentence description and a 1200×630 image with the page's numbers,
the source and the data-load date.

### 4.2 Content by page type

Image and description say the same thing. Every number has a period and a reference; no text evaluates.

| Page | Image title | Data lines | Footer (all) |
|---|---|---|---|
| Deputy (`/deputados/:id`, tabs) | Name, party-state | Legislative term and period covered; allowance spending in the period and the Chamber median; attendance at roll-call votes (part/total and %) and median | "Dados: Câmara dos Deputados · carga de dd/mm/aaaa · domínio" (data: Chamber of Deputies · data load of dd/mm/yyyy · domain) |
| Voting event | Proposal (acronym no./year) or description | Date and legislative body; outcome as recorded; tally `Sim` / `Não` / others | same |
| Legislative proposal | Acronym no./year | Summary (`ementa`; up to 220 characters, cut at a word boundary, with "…"); status; date of introduction | same |
| Party | Acronym and name | Legislative term; current caucus; number of deputies who passed through the party in the term | same |
| Parliamentary front | Title | Legislative term; number of members | same |
| Legislative body | Acronym and name | Type; number of members | same |
| Supplier with CNPJ | Name | CNPJ; total received in the year and number of deputies | same |
| Supplier with CPF | — | Generic section image; page with `noindex` | — |
| Listings, analyses, About | Section name | A fixed sentence about what the section shows | same |

`og:image:alt` and `<meta name="description">` repeat the data lines as running text, with at most 160
characters in the description.

### 4.3 Image generation

**Decision:** a JSX template converted to SVG by `satori` and rasterized to PNG by `@resvg/resvg-wasm`.

| Alternative | Reason for not using it |
|---|---|
| Fixed image per section | Does not show the page's content, which is the goal. |
| SVG as `og:image` | WhatsApp, X, LinkedIn and Facebook do not accept SVG. |
| Hand-built SVG + rasterizer | Text line wrapping (summaries, long names) would have to be implemented and tested separately; `satori` does the layout with flexbox. |
| Headless browser (Playwright) | Hundreds of MB in the image and one browser process per render. |
| `@resvg/resvg-js` (native) | One binary per platform; the `node:24-alpine` image (musl) requires the right package. The WASM version runs on any platform, at a higher CPU cost, offset by the cache. |

New dependencies (`dependencies`): `satori` and `@resvg/resvg-wasm` (both MPL-2.0). Fonts: Inter 400 and 700 in
TTF (OFL), in `fontes/` at the frontend root, copied by the `Dockerfile` (`COPY fontes /app/fontes`) and read
once at startup. The `.wasm` file is read from `node_modules/@resvg/resvg-wasm/`, present in the final
image (`npm ci --omit=dev`).

**Files:**

| File | Content |
|---|---|
| `app/resources/image.ts` | Route `imagens/:tipo/:id.png`. Validates `tipo` (closed list), `id` (integer or voting-event id) and parameters (`legislatura` ∈ references, `ano` ∈ years in the database); otherwise, 404. Fetches the data, calls the renderer, responds with a PNG. |
| `app/lib/image.server.tsx` | Templates (one component per type, same frame), loading of fonts and WASM, `render(element): Promise<Uint8Array>`, cache and concurrency cap. |
| `app/server/sharing.server.ts` | Data for each type, only through `getWithCache` (no visitor: the platform's bot is not the visitor and must not spend anyone's quota). |
| `app/components/sharing.tsx` | `PageMeta` (section 2.5). |

**Cache and cost:**
- In-memory (LRU) cache of 300 images. Key: `kind:id:parameters:dataVersion`, where `dataVersion` is the
  date of the latest data load (`dataStatus`). A new data load invalidates the images without an explicit process.
- Cap of 2 simultaneous renders and a 2 s wait queue; above that, 503 with `Retry-After: 5` (the
  same pattern as `HeavyQueries` in the backend).
- Response: `Content-Type: image/png`, `Cache-Control: public, max-age=3600, s-maxage=86400`,
  `ETag` = hash of the key. Cloudflare stores the image; the server only renders on each
  platform's first fetch.
- Measure to record during implementation: render time (median and p95) and PNG size per type, on the
  local stack, to confirm the cap.

### 4.4 Tags

Emitted by `PageMeta`:

```html
<title>{title} — NexoPúblico</title>
<meta name="description" content="{description}">
<link rel="canonical" href="{siteUrl}{path without parameters}">
<meta property="og:site_name" content="NexoPúblico">
<meta property="og:locale" content="pt_BR">
<meta property="og:type" content="website">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{description}">
<meta property="og:url" content="{siteUrl}{path without parameters}">
<meta property="og:image" content="{siteUrl}/imagens/{tipo}/{id}.png?{effective parameters}">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="{alt}">
<meta name="twitter:card" content="summary_large_image">
```

`canonical` and `og:url` are **without parameters**, because `robots.txt` excludes `/*?` from search engines and a
canonical URL with parameters would point to a non-crawlable URL. The image, on the other hand, carries the effective
parameters: whoever shares the 56th legislative term sees the image of the 56th.

### 4.5 Security

- The image route does not accept free text: all text in the image comes from the API, never from the URL.
- The deputy's photo (served by `camara.leg.br`) does not go into the image: fetching it would require calling another
  server during rendering, with no control over time or content.
- The concurrency cap and the LRU limit CPU and memory; the per-visitor page limit (60/min) also applies
  to `/imagens/*`.

### 4.6 Tests and acceptance

- Unit tests (Vitest, its first use in the frontend; script `"test": "vitest run"`): truncation of the summary,
  building of the description for each type (no adjectives; with unit and period), parameter validation.
- Rendering: a test generates the PNG for each type with fixed data and checks dimensions and the PNG signature.
- Acceptance: Facebook's "Sharing Debugger" and LinkedIn's "Post Inspector" show the preview of a deputy,
  voting-event and proposal page in the deployment; WhatsApp shows the card.

---

## 5. F2 — How to cite and permalink

### 5.1 Behavior

At the end of every page with data, a collapsible section "Como citar esta página" (how to cite this page; `<details>`,
works without JavaScript) with:

1. **Permalink** (section 2.4), with a copy button.
2. **Citation** in ABNT (NBR 6023:2018, online document), APA 7 and BibTeX, each in a `<pre>` with a
   copy button and, for BibTeX, a link to download the `.bib`.
3. **Data origin**: for each Chamber file used by the page, the dataset name, the year, the
   file URL, the data-load date and the SHA-256 of the loaded file.
4. **Limitation**, always visible: "O NexoPúblico guarda só a versão mais recente de cada conjunto. Se a
   Câmara corrigir um dado, esta página passa a mostrar o valor corrigido, e o hash acima muda. Para
   reproduzir um resultado, guarde o hash e baixe o arquivo da Câmara." (NexoPúblico keeps only the most recent
   version of each dataset; if the Chamber corrects a value, this page shows the corrected value and the hash above
   changes; to reproduce a result, keep the hash and download the Chamber's file.)

Example (ABNT):

> NEXOPÚBLICO. **Fulano (PL-SP): gastos da cota parlamentar na 57ª legislatura**. Dados da Câmara dos
> Deputados, arquivo Ano-2025.csv.zip, carga de 19 out. 2026 (SHA-256 4f1c…9a2e). Disponível em:
> https://…/deputados/220593?legislatura=57. Acesso em: 21 out. 2026.

### 5.2 Backend

The hash and URL of each file are already recorded in `controle.carga` (`hash_conteudo`, `origem`), but they are
not exposed by the API. Change to `/api/sobre/dados`:

| Layer | Change |
|---|---|
| `core/model/query/ReferenceQueries` | `LatestDataLoad` gains `int loadId`, `String origin` (URL of the file or of the API) and `String sha256` (hexadecimal; null for loads through the API). |
| `repository/adapter/query/ReferencesQueryAdapter.dataStatus()` | The `SELECT` adds `id, origem, encode(hash_conteudo, 'hex')`. Same `DISTINCT ON`. |
| `presentation/response` + mapper | Three new fields in the response. The existing ones do not change. |
| Cache | Unchanged: `situacao-dados` is already cleared at the end of each data load. |

Test: `QueriesIntegrationTest` checks the new fields against the test database, whose parliamentary-front and
expense files go through the real ingestion path and therefore have a hash.

### 5.3 Frontend

| File | Content |
|---|---|
| `app/lib/citation.ts` | Pure functions `abnt(c)`, `apa(c)`, `bibtex(c)` over a `Citation` type {title, permalink, accessedAt, files[]}. Dates in each standard's format (ABNT: "21 out. 2026"). BibTeX escaping (`{}`, `%`, `&`, `_`). |
| `app/lib/citation.ts` | `RESOURCES_BY_PAGE`: map from each page to the `controle.carga` resources it uses (e.g. deputy spending → `despesas`; voting event → `votacoes`, `votacoes_votos`, `votacoes_orientacoes`). |
| `app/components/citation.tsx` | `HowToCite`: the section in 5.1. Reuses `CopyLink` (generalized into `CopyText`) from `components/ui.tsx` and `downloadCsv` (generalized into `downloadFile`) from `lib/csv.ts`. |

The citation title is the same as the one in `PageMeta`; the page passes a single object to both. The access date is
the server's date in the Brasília time zone (`lib/dates.ts`), since it is the date the content was generated.

Author: NexoPúblico, with Gustavo Machado as the responsible person (decision D-3).

### 5.4 Tests and acceptance

- `citation.test.ts`: the three formats for a deputy page and a voting-event page, compared with texts
  written by hand from the standards; BibTeX with special characters.
- `permalink.test.ts`: parameter order, resolved defaults, empty parameters omitted.
- Acceptance: the downloaded `.bib` is read without errors by Zotero and by `biber`.

---

## 6. F3 — Sitemap and indexing

### 6.1 Behavior

`/sitemap.xml` is a sitemap index (sitemaps.org protocol 0.9). Each child sitemap has up to 10,000 URLs
(the protocol limit is 50,000; the smaller size limits memory per request). `robots.txt` now
points to the index.

| File | Content | `lastmod` |
|---|---|---|
| `/sitemaps/paginas.xml` | Fixed pages: `/`, listings, analyses, `/sobre`, `/dados` (F4) | date of the latest data load |
| `/sitemaps/deputados-{n}.xml` | Deputies with a mandate in a legislative term that has voting events or expenses in the database | `concluida_em` of the data load in `core.deputado.carga_id` |
| `/sitemaps/proposicoes-{n}.xml` | All proposals in the database | same, `core.proposicao.carga_id` |
| `/sitemaps/votacoes-{n}.xml` | All voting events | same, `core.votacao.carga_id` |
| `/sitemaps/partidos-{n}.xml`, `frentes-`, `orgaos-` | Parties and parliamentary fronts of the legislative terms in the database; legislative bodies with members or events in the database | same |
| `/sitemaps/fornecedores-{n}.xml` | Only suppliers with a CNPJ (14 digits) and expenses in the database | latest expense data load in which they appear (`core.fornecedor` has no `carga_id`) |

No `changefreq` or `priority`: Google states that it ignores both.

### 6.2 Backend

The sitemap needs every id, and the public API paginates at 50 items (108 thousand proposals in 2025 alone
would require 2,200 calls). Hence an **internal** endpoint (outside the public documentation, with the `INTERNO`
(internal) credential), with pages of 10,000:

```
GET /interno/indice                     → { tipos: [ { tipo, total, atualizadoEm } ] }
GET /interno/indice/{tipo}?pagina=1     → { itens: [ { id, atualizadoEm } ], pagina, totalPaginas }
```

| Layer | Element |
|---|---|
| `core/model/query` | `IndexQueries` with `Kind(kind, total, updatedAt)` and `Item(String id, OffsetDateTime updatedAt)` |
| `core/port/query` | `IndexQueryPort`: `kinds()`, `items(IndexKind kind, int page, int items)` |
| `core/model` | `enum IndexKind { DEPUTADOS, PROPOSICOES, VOTACOES, PARTIDOS, FRENTES, ORGAOS, FORNECEDORES }` |
| `repository/adapter/query` | `IndexQueryAdapter`: one query per kind with the criterion of 6.1, `ORDER BY id LIMIT :itens OFFSET :deslocamento` (`OFFSET` over the primary key is enough for a few dozen pages) |
| `application/usecases/cases/references` | `ListIndexUsecase` |
| `application/service` | `ReferencesService.index(...)`, with `@Cacheable("indice")` (entry cap in `CacheConfig`; cleared at the end of data loads like the others) |
| `presentation/api` | `InternalApi`: the two `GET`s above. `@Hidden`, like the rest of `/interno` |

The inclusion criterion for each kind is documented in the adapter's Javadoc and is the same as in 6.1.

### 6.3 Frontend

| File | Content |
|---|---|
| `app/resources/robots.ts` | `/robots.txt` with the current text of `public/robots.txt` plus `Sitemap: {siteUrl}/sitemap.xml`. `public/robots.txt` is removed. |
| `app/resources/sitemap.ts` | `/sitemap.xml` (index, built from `/interno/indice`) and `/sitemaps/:arquivo` (validates `{tipo}-{n}.xml` or `paginas.xml`; otherwise, 404). XML with escaping of `&`, `<`, `>`, `'`, `"`. |
| `app/lib/xml.ts` | XML escaping and building, shared with F6. |

Response: `Content-Type: application/xml; charset=utf-8`, `Cache-Control: public, max-age=21600`. The
sitemaps read the backend with the `INTERNO` credential, without a visitor.

**`noindex`** (via `PageMeta index={false}`): `/busca`, page not found, error pages,
supplier with CPF, `/incorporar/*` (F5).

### 6.4 Actions outside the code (by the domain owner)

1. Verify the domain in Google Search Console and Bing Webmaster Tools (TXT record in Cloudflare's DNS).
2. Submit `/sitemap.xml` to both.
3. The impression and click measures stay in those dashboards; they are not copied to the site.

### 6.5 Tests and acceptance

- `IndexIntegrationTest`: totals and pages per kind in the test database; supplier with CPF absent;
  `pagina` beyond the total returns an empty list; without the credential, 401.
- `xml.test.ts`: escaping.
- Acceptance: the index and one child sitemap pass the Search Console validator; the number of URLs submitted
  matches `total` from `/interno/indice`.

---

## 7. F4 — Downloadable dataset

### 7.1 Behavior

A `/dados` page with the available datasets, per year: `.csv.gz` file, number of rows, size, SHA-256,
generation date and source data loads. Each dataset has a data dictionary (name, type, unit and definition
of each column) on the page and in `datapackage.json` (Frictionless Data Package).

### 7.2 Datasets

| Dataset | Granularity | Partition | Main columns | Source |
|---|---|---|---|---|
| `metricas-deputados` | deputy × year | year | deputy id (Chamber), name, legislative term, party and state at year end, net spending (R$), entries, **numerators and denominators** of voting attendance, party loyalty, government alignment, meeting attendance; proposals introduced and enacted into law | `leitura.resumo_deputado` |
| `despesas` | allowance entry | year | date, deputy, party and state on the date, category, supplier document, name, document amount, disallowed amount (`glosa`), net amount (R$), document URL | `core.despesa_*` |
| `votacoes` | voting event | year | id, date, legislative body, description, proposal, outcome, tally | `core.votacao` |
| `votos` | roll-call vote | year | voting-event id, deputy, party and state on the date, vote, party guidance, government guidance | `core.voto_*` |
| `proposicoes` | legislative proposal | year of introduction | id, acronym, number, year, summary (`ementa`), status, date of introduction, topics (`\|`), ids of the deputy authors | `core.proposicao` and child tables |

`metricas-deputados` is the dataset that exists only here: the others reorganize data that the Chamber already publishes,
with keys resolved across files. Publishing numerators and denominators, and not only percentages, makes it possible to
redo the metrics with another criterion.

**Format:** CSV RFC 4180, UTF-8 without BOM, comma separator, decimal point, ISO 8601 dates, amounts in
reais with two decimal places (the database stores cents), empty = missing; compressed with gzip.

**Text values are not altered.** The formula protection used in the CSV of the site's tables (an apostrophe
before `= + - @`) would change the data. The dictionary warns that text fields may start with these
characters and recommends importing them as text in spreadsheets.

### 7.3 Backend

**Generation flow**, inside the data-load lock, after a data load that wrote something:

```mermaid
sequenceDiagram
    autonumber
    participant S as SynchronizationService
    participant U as GenerateDatasetExportsUsecase
    participant A as ExportStoragePort (disk)
    participant E as DatasetExportPort (database)
    participant R as DatasetExportRecordPort
    participant DB as Postgres

    S->>U: execute(year, affected datasets)
    loop each dataset
        U->>A: newTemporaryFile()
        U->>E: write(dataset, year, gzip output + SHA-256)
        E->>DB: COPY (SELECT …) TO STDOUT WITH (FORMAT csv, HEADER)
        U->>A: publish(temporary, dataset, year) — atomic rename
        U->>R: register(dataset, year, rows, bytes, sha256, source data loads)
        U->>A: deletePrevious(dataset, year)
    end
```

| Layer | Element | Responsibility |
|---|---|---|
| `core/model` | `ExportDataset` (enum), `DatasetExport` (record: dataset, year, rows, bytes, sha256, generatedAt, loads) | |
| `core/port` | `DatasetExportPort.write(ExportDataset, int year, OutputStream)` → rows | Querying and writing the CSV |
| `core/port` | `ExportStoragePort` | Temporary file, atomic publication, opening for reading, deleting previous versions |
| `core/port` | `DatasetExportRecordPort` | `controle.exportacao`: record and list |
| `repository/adapter` | `DatasetExportAdapter` | `COPY … TO STDOUT` via `PGConnection.getCopyAPI()`; one `SELECT` per dataset in `resources/exportacao/{conjunto}.sql` (like `resources/carga/`) |
| `infrastructure/export` | `DiskExportStorage` | Directory `nexopublico.exportacao.diretorio` (`NEXO_DIRETORIO_EXPORTACAO`), files `{conjunto}-{ano}-{sha256[0..12]}.csv.gz` |
| `application/usecases/cases/export` | `GenerateDatasetExportsUsecase`, `ListDatasetExportsUsecase`, `OpenDatasetExportUsecase` | |
| `application/service` | `DatasetExportService` | Reading with `@Transactional(readOnly = true)`; generation called by `SynchronizationService` |
| `presentation/api` | `DataApi` (`@Tag(name = "Base para download")`) | see the contract below |
| `presentation/api` | `AdminDataLoadsApi` | `POST /admin/exportacoes/{ano}`: regenerates manually |

The `DatasetExportPort` interface lives in `core` and knows nothing about PostgreSQL; `COPY` is an adapter detail, as
in ingestion.

**Migration `V8__exportacoes.sql`:**

```sql
CREATE TABLE controle.exportacao (
    id          integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conjunto    text        NOT NULL,
    ano         smallint    NOT NULL,
    arquivo     text        NOT NULL,
    linhas      integer     NOT NULL,
    bytes       bigint      NOT NULL,
    sha256      bytea       NOT NULL,
    cargas      integer[]   NOT NULL,       -- controle.carga de origem
    gerada_em   timestamptz NOT NULL DEFAULT now(),
    atual       boolean     NOT NULL DEFAULT true
);
CREATE UNIQUE INDEX exportacao_atual_idx ON controle.exportacao (conjunto, ano) WHERE atual;
```

**When it runs:** `SynchronizationService` calls `GenerateDatasetExportsUsecase` at the end of `loadYear`,
`loadExpenses` and `recalculateSummaries`, only for the datasets whose data loads finished as `CONCLUIDA`
(not `SEM_MUDANCAS`). A failure in the export is logged and does not undo the data load: the data in the database is
already correct, and the previous export remains published.

**HTTP contract:**

```
GET /api/dados
  → { conjuntos: [ { conjunto, titulo, descricao, anos: [ { ano, url, linhas, bytes, sha256, geradaEm,
                     cargas: [ { cargaId, origem, sha256 } ] } ], dicionario: "/api/dados/{conjunto}/datapackage.json" } ] }

GET /api/dados/{conjunto}/{ano}.csv.gz
  → 200 application/gzip, Content-Disposition: attachment; filename="nexopublico-{conjunto}-{ano}.csv.gz"
    ETag: "{sha256}", Cache-Control: public, max-age=3600, Accept-Ranges: bytes (206 for Range)

GET /api/dados/{conjunto}/datapackage.json
  → Data Package with resources (one per year), schema (Table Schema), sources (Chamber files + SHA-256),
    licenses (decision D-2), created, version
```

**Two adjustments to the existing infrastructure:**
1. `CacheHttpFilter` keeps the whole body in memory (`ContentCachingResponseWrapper`) to compute the
   ETag. A file of tens of MB cannot go through it: `/api/dados/*/*.csv.gz` is excluded from the filter, and the
   controller sets `ETag` (the SHA-256, already known) and `Cache-Control`.
2. Download quota: `DownloadsPerClient` (same design as `RequestsPerClient`), 30 files per IP per
   hour, 429 with `limite: "cota"`. Without it, the general limit (120 req/min) would let a single IP transfer
   gigabytes per minute. Cloudflare caches the files (stable URL, `ETag`), which reduces the transfers
   that reach the server; check at deployment whether the `.gz` extension is among those it caches by
   default, or create a Cache Rule.

### 7.4 Frontend

- `app/routes/data.tsx`: table per dataset and year (reuses `Table`), dictionary for each dataset (read from
  `datapackage.json`), button to copy the SHA-256, `HowToCite` (F2) and `PageMeta` (F1).
- **JSON-LD `schema.org/Dataset`** on `/dados`, one per dataset: `name`, `description`, `creator`,
  `license`, `temporalCoverage`, `spatialCoverage` ("Brasil"), `isBasedOn` (Chamber URLs) and
  `distribution` (`DataDownload` with `contentUrl` and `encodingFormat`). This is what Google Dataset Search reads.
- "Base para download" (downloadable dataset) link in the header of `/sobre` and in the footer.

### 7.5 Tests and acceptance

- `DatasetExportIntegrationTest`: generates the datasets from the test database; checks the header, the number of rows
  (equal to the source's `count(*)`), the file's SHA-256, `ETag`, `Range` (206) and 304 with `If-None-Match`.
- Round-trip test: re-reading the `metricas-deputados` CSV recalculates the metrics shown in
  `/api/deputados/{id}` for the deputies in the test database.
- Acceptance: Google's Rich Results Test recognizes the `Dataset`s on `/dados`; `datapackage.json` passes
  `frictionless validate`.

---

## 8. F5 — Embeddable charts

### 8.1 Behavior

On pages with these charts, an "Incorporar" (embed) control (`<details>`) shows the `<iframe>` code and a
preview. The embedded chart shows a title, the period, the chart, a caveat, "Fonte: Câmara dos Deputados ·
NexoPúblico · dados de dd/mm/aaaa" (source: Chamber of Deputies · NexoPúblico · data as of dd/mm/yyyy) and a link to the full page (`target="_blank"`).

| Embed | URL | Chart reused |
|---|---|---|
| A deputy's monthly spending in a year | `/incorporar/deputados/:id/gastos?ano=` | `MonthlyColumns` |
| Outcome of a voting event by party | `/incorporar/votacoes/:id` | `StackedBar` by party |
| Monthly allowance series for the Chamber | `/incorporar/gastos?ano=` | `MonthlyColumns` |

Optional parameters: `tema=claro|escuro` (light|dark; default: the reader's system setting).

### 8.2 Frontend

- **Routes** (they are pages, so they live in `app/routes/`): `app/routes/embed/layout.tsx` and one page per
  embed, with no dotted names. The pages export `handle = { frame: false }`.
- **`root.tsx`:** `Layout` reads `useMatches()`; if any route has `handle.frame === false`, it does not render
  `Header`, `Footer`, `SourceNotice` or `ProgressBar`. This is the only change to the root layout.
- **Data:** only `getWithCache` (10 min TTL), without a visitor: the readers of a news article do not spend their own
  API quota when viewing the chart. The keys are bounded by validation (existing id, `ano` ∈ years in the database).
- **No mandatory JavaScript:** the charts are SVG rendered on the server. With JavaScript, the page
  sends its height to the host site via `postMessage({ tipo: "nexopublico:altura", altura })`; the code
  snippet offered includes the optional listener, and without it the `<iframe>`'s fixed height applies.
- **`components/embed.tsx`:** `Embed` (the control in 8.1), with the code built from the
  permalink (section 2.4).
- **Visits:** counted with `tipo = incorporado` (F0); the origin is the site that embedded the chart.

### 8.3 Caddy

Today every response has `frame-ancestors 'none'`. The embed pages must be displayable in an
`<iframe>` by any site:

```caddy
@incorporar path /incorporar/*
header @incorporar Content-Security-Policy "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; img-src 'self' data:; connect-src 'self'; object-src 'none'; base-uri 'self'; form-action 'none'; frame-ancestors *"
```

and the general block now applies to `not path /incorporar/*`, so that the order of the `header` directives does not decide
which policy wins. On embedded pages, `form-action 'none'`: they have no forms. The risk of
*clickjacking* is low because the pages only read public data, with no session and no action with side effects.

### 8.4 Tests and acceptance

- Test of the `Caddyfile` on the local stack: `/incorporar/*` with `frame-ancestors *`, all other pages with `'none'`.
- Acceptance: a local HTML page with the `<iframe>` shows the chart in light and dark mode; without JavaScript, the chart
  appears at the fixed height; an embedded visit shows up in F0 with the host page's origin.

---

## 9. F6 — Atom feeds

### 9.1 Feeds

| Feed | URL | Entries |
|---|---|---|
| Plenary voting events | `/feeds/votacoes.xml` | 50 most recent voting events with `orgao=PLEN` |
| Deputy | `/feeds/deputados/:id.xml` | 50 most recent items among the deputy's votes and authored proposals, with `<category term="voto">` or `"proposicao"` |
| Topic | `/feeds/temas/:tema.xml` | 50 most recent proposals on the topic (`ordenarPor=apresentacao`) |

Atom 1.0 (RFC 4287) instead of RSS 2.0: dates in RFC 3339, a mandatory `id` per entry and typed content.

### 9.2 Format

- `feed/id` and `entry/id`: `tag:` URIs (RFC 4151) with the fixed date of the feeds' first publication, a constant
  in the code: `tag:{domain},2026-11-01:votacao/{id}`. An entry's `id` never changes.
- `entry/updated`: date of the voting event or of the introduction; `feed/updated`: the latest among the entries.
- `entry/title` and `entry/content type="text"`: facts, in the tone of the pages. E.g.: "Votou Sim em PL 1/2024 —
  orientação do partido: Sim; do governo: Não; resultado: aprovada (Plenário, 20/10/2026)" (voted Yes on PL 1/2024 —
  party guidance: Yes; government: No; outcome: approved).
- `link rel="alternate"` to the entry's page; `link rel="self"` to the feed.
- Each feed's footer (`subtitle`): source, update frequency ("uma carga por dia; a entrada aparece
  depois da carga que a traz": one data load per day; an entry appears after the load that brings it) and a link to the methodology.

### 9.3 Implementation

| File | Content |
|---|---|
| `app/resources/feed.ts` | The three routes. Validates `id` and `tema` (against the references); otherwise, 404. |
| `app/lib/atom.ts` | Builds the XML from `{ feed, entries[] }`, on top of `app/lib/xml.ts` (F3). Pure function, tested. |
| `app/server/*.server.ts` | Reuses the existing functions (`listVotingEvents`, the deputy's votes and proposals, proposals by topic), in the `getWithCache` version (15 min TTL). |

Response: `Content-Type: application/atom+xml; charset=utf-8`, `Cache-Control: public, max-age=900`, `ETag`
and 304 for `If-None-Match` (feed readers poll periodically). Discovery: `PageMeta feed={…}` emits
`<link rel="alternate" type="application/atom+xml">`, and the pages show the "Acompanhar (Atom)" (follow) link with a
sentence explaining what a feed is.

No change in the backend: the listings already have the necessary filters (`orgao`, `tema`, `ordenarPor`).

### 9.4 Tests and acceptance

- `atom.test.ts`: escaping, stable ids, entry order, `updated`.
- Acceptance: the three feeds pass the W3C validator (validator.w3.org/feed) and are read by a common feed reader.

---

## 10. Delivery plan

Each row is one commit (or a few), with the suite passing, as in the security fixes. Backend and
frontend are separate repositories; the order respects the dependencies.

### Phase A — common base (S/M)

| # | Repo | Deliverable | Depends on |
|---|---|---|---|
| A1 | frontend | `NEXO_SITE_URL` in `config.server.ts`, startup warning, `siteUrl` in the root loader | — |
| A2 | frontend | `PageMeta` with only title and description; replacement of the 25 `<title>`s; `noindex` on the pages listed in 6.3 | A1 |
| A3 | frontend | `app/resources/` and `robots.ts` (removes `public/robots.txt`) | A1 |
| A4 | frontend | `countVisit` only for documents and `.data` (2.3) | A3 |
| A5 | frontend | `permalink.ts`; Vitest configured (the `effective` values come with F2 and F5, where they are used) | — |
| A6 | both | `NEXO_SITE_URL` in `compose.yaml` (derived from `NEXO_DOMINIO`); frontend conventions (`app/resources/`, `PageMeta`, permalink, tests) in the frontend `README` | A2–A5 |

### Phase B — measurement (F0, M)

| # | Repo | Deliverable |
|---|---|---|
| B1 | backend | `VisitOrigin`, `PreviewPlatform` and tests |
| B2 | backend | V7, ports, adapters, `RecordVisitUsecase` with origin, `RecordFileAccessUsecase`, `/interno/acessos` |
| B3 | backend | `/api/sobre/visitas` with origins and accesses (threshold of 5) |
| B4 | frontend | sending `referer` and `tipo`; `accesses.server.ts`; tables on `/sobre` |

Phase B comes before F1–F6 so that there is a reference period without the new features.

### Phase C — preview, citation and indexing (F1, F2, F3)

| # | Repo | Deliverable |
|---|---|---|
| C1 | backend | `LatestDataLoad` with `loadId`, `origin`, `sha256` (F2) |
| C2 | frontend | `citation.ts`, `HowToCite` on the pages with data (F2) |
| C3 | frontend | dependencies, fonts, `image.server.tsx`, image route, templates per type, cache and cap (F1) |
| C4 | frontend | complete `PageMeta` (Open Graph and Twitter) with the images (F1) |
| C5 | backend | `/interno/indice` (F3) |
| C6 | frontend | `sitemap.ts`, `xml.ts`, `Sitemap:` line in robots (F3) |
| C7 | — | Search Console and Bing (6.4), validations from 4.6 and 6.5 in the deployment |

### Phase D — downloadable dataset (F4, L)

| # | Repo | Deliverable |
|---|---|---|
| D1 | backend | V8, ports, `DiskExportStorage`, `DatasetExportAdapter` and the first dataset (`metricas-deputados`) |
| D2 | backend | remaining datasets (one commit per dataset, with the `.sql` and the count test) |
| D3 | backend | `DataApi`, exclusion in `CacheHttpFilter`, `DownloadsPerClient`, `/admin/exportacoes` |
| D4 | backend | trigger in `SynchronizationService`; `datapackage.json` |
| D5 | frontend | `/dados` with dictionary, JSON-LD and citation |
| D6 | deployment | export volume in `compose.yaml`; Cloudflare Cache Rule, if needed |

### Phase E — embedding and feeds (F5, F6)

| # | Repo | Deliverable |
|---|---|---|
| E1 | frontend | `handle.frame` in `root.tsx`; `routes/embed/` with the three pages |
| E2 | backend | `Caddyfile` with the policy in 8.3 |
| E3 | frontend | `Embed` on the source pages; height via `postMessage` |
| E4 | frontend | `atom.ts`, `feed.ts`, discovery links and "Acompanhar (Atom)" |

### Documentation

Along with each phase: `arquitetura.md` (`export` packages, file routes, error table with the download 429),
the `README` of both repositories (variables `NEXO_SITE_URL` and `NEXO_DIRETORIO_EXPORTACAO`) and
`/sobre` (method of each new F0 measure and of the downloadable dataset).

---

## 11. Decisions

Made on 2026-10-21.

| Id | Decision | Choice |
|---|---|---|
| D-1 | Public domain (`NEXO_SITE_URL`) | `https://nexopub.gfmachado.dev.br`. Not yet deployed: the steps in Cloudflare, Search Console and Bing go into a deployment checklist |
| D-2 | License of the derived data (F4) and of the images (F1) | CC BY 4.0, with the Chamber of Deputies cited as the source. Check the terms of use of the Chamber's Open Data before publishing the dataset |
| D-3 | Author in citations (F2) | NexoPúblico as institutional author and Gustavo Machado as the responsible person (`editor` in BibTeX) |
| D-4 | Supplier with CPF (F1, F3, F4) | Excluded from the sitemap, previews and feeds; CPF masked (`***.456.789-**`) in the downloadable dataset, with the name kept. The site stays as it is |
| D-5 | Visit origins on `/sobre` (F0) | Published, only those with 5 or more visits in 30 days |
| D-6 | Embedding by any site (F5) | `frame-ancestors *` (recommendation, no objection recorded) |
| D-7 | Text in the dataset CSVs (F4) | Unaltered, with a warning in the data dictionary |

## 12. Risks and limitations

| Risk | Effect | Mitigation |
|---|---|---|
| Image rendering slower than expected (WASM) | 503 on previews at peaks | Three-level cache (LRU, Cloudflare, platform); concurrency cap; p95 measured in C3 |
| Duplicate content for search engines (deputy tabs with similar content) | Partial indexing | Canonical URL per page; distinct titles and descriptions per tab |
| Downloadable dataset used to republish without attribution | Loss of credit | License with attribution (D-2), ready-made citation and SHA-256 for verification |
| Forged Referer inflates an origin | Distorted F0 measure | Origin only on each browser's first page of the day; cap of 500 origins; publication threshold |
| Data corrected by the Chamber after a citation | Citation points to a value that has changed | File hash in the citation and explicit warning (5.1) |
| Export volume grows every year | Disk | One version per dataset and year; size measured in D1 and recorded in the `README` |

---

## 13. Implementation status

Implemented on 2026-10-21, in phases A to E, with one commit per item. Measurements on the local stack (laptop, Postgres
and backend in Docker, 2025 data loaded), without Cloudflare.

| Id | Result | Measurement |
|---|---|---|
| F0 | Origins and accesses on `/sobre` ("De onde vêm as visitas"). | Cap of 500 origins and threshold of 5 visits covered by integration tests. |
| F1 | Images for deputy, voting event, proposal, party, parliamentary front, legislative body, supplier with CNPJ and 13 sections. | Rendering without cache: median 0.16 s, p95 0.18 s (30 deputies); PNG of about 124 KB. |
| F2 | "Como citar" on 20 pages (detail pages, deputy tabs, analyses, spending, parties, comparison, `/dados`). | — |
| F3 | Internal index, `sitemap.xml` and sitemaps per kind. | 144,569 URLs in 21 files; up to 0.55 s per index call. |
| F4 | Six datasets on `/dados` and `/api/dados`. | One year generated in 3.3 s, 11 MB across the six files. |
| F5 | Three embeddable charts and the per-path Caddy CSP. | Checked on a host page (headless Chrome) and in Caddy 2.11. |
| F6 | Three Atom feeds with discovery on the pages. | Well-formed XML; 304 with ETag. |

**Deviations from the text above:**
- F0: `VisitOrigin.from(referer)` does not receive the site's host; the site's server only sends the external Referer. The
  'incorporado' kind is decided by the `/incorporar/*` path, because the middleware does not know the route's `handle`.
- F1: `satori` pinned at 0.33.5 (2026-09-22), prior to the sequence of 58 versions published in October 2026;
  `fflate` forced to 0.7.5 (fixes GHSA-px8p-9vwx-vf98; `satori` only uses `inflateSync`). Fonts from
  `@fontsource/inter` (WOFF) instead of TTF in the repository. A symbolic (voice) vote is shown without a tally.
- F2: search listings (voting events, proposals, legislative bodies, agenda, parliamentary fronts, deputies) have no "Como citar": their
  default period is applied by the API and does not come back in the response, so the permalink could not pin it.
- F3: `getWithCache` gained a cap of 1000 entries, because images, feeds and embedded charts use ids from the URL
  as the key.
- F4: six datasets, not five. Party guidance does not go into `votos`: the Chamber publishes guidance per
  caucus, and parties in a bloc follow the bloc's guidance; the `orientacoes` dataset carries the guidance as published.
  `despesas` has no entry identifier: the internal id changes on every reload of the year.
- F5: the deputy chart is "spending by category in the year", because the API has no monthly series per deputy. In
  the review, the description of the monthly series on `/gastos` was corrected: it is by reference (accrual) month, not by the
  date of the fiscal document.
- F6: the voting-events feed explicitly requests the last year (the listing's default is 90 days, which would leave the feed
  empty during recesses). Chamber dates and times without a time zone are treated as Brasília time.

**Outside the code:** the Cloudflare, search-engine and external-check steps are in
`implantacao/README.md`, section 10.
