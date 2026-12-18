# NexoPúblico — backend architecture

What the backend is for, the contract of each layer and how data moves through it. When in doubt about where new
code belongs, the answer should be here.

Related documents:

- [`camara-api-er.md`](camara-api-er.md): how the Chamber API organizes its data and how the database stores it.
- [`relatorio-api-camara-modelagem.pdf`](relatorio-api-camara-modelagem.pdf) (Portuguese): the initial research on
  the API and the data model.
- [`spec-circulacao.md`](spec-circulacao.md): previews, citation, sitemap, downloadable dataset, embeddable charts,
  feeds and visit origin.
- [`spec-contas-ia-infra.md`](spec-contas-ia-infra.md): accounts, followed items, personal API key and the shape of
  the production infrastructure.
- [`cargas.md`](cargas.md): running and checking data loads.
- [`desempenho.md`](desempenho.md): performance bottlenecks and the optimizations applied.

---

## 1. Goals

### 1.1 The product

**NexoPúblico** turns the open data of Brazil's Chamber of Deputies (Câmara dos Deputados) into searches and metrics
that are easy to understand: how much each deputy spends, how they vote, what they propose and how bills move
forward. Anyone can search with filters (deputy, party, state (UF), topic, period, text), and every number comes with
an explanation of how it was calculated.

It is also a portfolio project, which adds two constraints: anyone must be able to use it without signing up, and the
reason behind each technical choice must be written down (this folder and the site's "Sobre o projeto" page).

### 1.2 Where each concern lives

| Concern | Where |
|---|---|
| Layered architecture with controlled dependencies | Sections 2 and 3 |
| Integration with an external API | `infrastructure/chamber`: `Raw` DTOs for the 79 endpoints, one client per API section, tests against the real API |
| Data ingestion at volume | The Chamber's bulk files loaded with `COPY` + SQL scripts, validated before they replace data, skipped by hash when unchanged (section 4.2) |
| Modeling for querying | `controle` / `core` / `leitura` / `conta` schemas, integer keys, partitioned fact tables, summary tables ([`camara-api-er.md`](camara-api-er.md), section 9) |
| Numerical processing | In-memory vote matrix with bitsets (`core/rule/AgreementMatrix`): proximity, party loyalty, cohesion, clustering |
| Public API under load | Validation, per-IP token bucket, transaction timeouts, bounded pagination, a cap on concurrent heavy queries, caches |
| Integration tests | Embedded Postgres and the Chamber's files served locally: no Docker, no internet (section 7) |

---

## 2. Principles

1. **The database is the application's source, not a cache.** The Chamber only feeds the database. A visitor's
   search never calls the Chamber; the one exception is the on-demand queue (section 4.2), which runs in the
   background.
2. **Dependencies point inward.** `core` depends on nothing in the project; the other layers depend on it
   (section 3.2).
3. **Each boundary has its own data format.** HTTP uses `Request`/`Response` records, the Chamber uses `Raw` records
   and JPA uses entities. Inside, services and use cases exchange `core` models and application DTOs. Conversion at
   each boundary is explicit, done by mappers.
4. **One use case = one class = one operation.** Each use case is a short pipeline of steps, testable in isolation.
5. **Business rules live in `core/rule`, pure.** Party loyalty, cohesion, outliers and the other calculations are
   functions without Spring, a database or HTTP.

---

## 3. Layers

### 3.1 Packages

```
br.dev.gfmachado.nexopublico
├── presentation            Inbound adapters: HTTP and the clock
│   ├── api                 Endpoint interfaces: routes + OpenAPI documentation
│   ├── controller          Implementations of the api interfaces
│   ├── filter              ApiKeyFilter (personal API key; needs the application layer)
│   ├── mapping             Request→input and result→Response conversions
│   ├── request             XRequest: incoming parameters
│   ├── response            XResponse: returned JSON
│   ├── scheduling          Scheduled jobs (section 4.4)
│   └── validation          ErrorHandling (Problem Details) and parameter errors
├── application             Orchestration
│   ├── dto                 Inputs and outputs that are not core models
│   ├── mapping             Chamber Raw→core model conversions
│   ├── service             One facade per feature: transaction, cache, choice of use case
│   └── usecases
│       ├── contracts       Usecase<E, S>
│       └── cases           One class per operation, grouped by feature
├── core                    Pure domain
│   ├── model               Domain models; model/query holds the read models of the searches
│   ├── rule                Rules and calculations
│   ├── port                Interfaces the core needs (port/query: searches; port/account: accounts)
│   └── exception           Domain exceptions
├── repository              Persistence: implements the database ports
│   ├── adapter             Port implementations (adapter/query, adapter/account)
│   ├── entity, jpa         JPA entities and Spring Data repositories (four small tables)
│   └── mapping             Entity ↔ core model
└── infrastructure          Technical adapters and configuration
    ├── account             Argon2id hashing, Pwned Passwords client, SMTP sender
    ├── cache               Caffeine caches, Cache-Control per route, Cloudflare purge
    ├── chamber             Chamber API clients and Raw DTOs; chamber/files: bulk files and the allowance file
    ├── documentation       OpenAPI header (springdoc): /swagger-ui.html and /v3/api-docs
    ├── export              Downloadable dataset files on disk (atomic publication)
    ├── logging             X-Request-Id in the MDC of every log line and in the response
    ├── security            Spring Security, per-IP and per-key rate limit
    └── time                The application Clock
```

### 3.2 Dependency rule

```mermaid
flowchart LR
    P[presentation] --> A[application]
    P --> C[core]
    A --> C
    A --> CH[infrastructure/chamber]
    R[repository] --> C
    I[infrastructure] --> C
```

| Layer | May depend on | May not depend on |
|---|---|---|
| `presentation` | `application`; `core` models, rules and exceptions | `repository`, `infrastructure` |
| `application` | `core`; `infrastructure/chamber` (synchronization use cases and the `Raw` mappers only) | `presentation`, `repository` |
| `core` | the JDK (enums with a published code carry Jackson's `@JsonValue`) | any other layer, Spring, JPA |
| `repository` | `core` (implements its ports) | `application`, `presentation`, `infrastructure` |
| `infrastructure` | `core` (implements ports such as `EdgeCachePort`, `PasswordHashPort`, `EmailSendingPort`, `SourceProbePort`, `ExportStoragePort`) | `application`, `presentation`, `repository` |

`application` sees the database and the outside world only through `core` ports; Spring injects the
implementations from `repository/adapter` and `infrastructure`. The rule is kept by review, not by an automated
test. One known exception: `DataApi` and `QueriesApi` read the request attribute name
`RateLimitFilter.CLIENT_ATTRIBUTE` from `infrastructure/security`.

### 3.3 Contract of each layer

#### presentation/api and presentation/controller

One interface per feature holds the routes, parameters and OpenAPI annotations (springdoc builds the Swagger UI from
them); it has no logic. `@ParameterObject` shows each field of the `Request` as a query parameter. `QueriesApi`
groups the public searches other than deputies as nested interfaces, one per feature, implemented by the nested
classes of `QueriesController`.

A controller does three things: converts the `Request` into the service's input, calls the service and converts
the result into a `Response`.

```java
@RestController
public class DeputiesController implements DeputiesApi {

    @Override
    public DeputySpendingResponse spending(int id, DeputySpendingRequest request) {
        return spendingMapper.toResponse(service.spending(spendingMapper.toDto(id, request)));
    }
}
```

- **Must not:** contain business rules, access ports, build queries.

#### presentation/request, response and mapping

Immutable records that mirror the public HTTP contract, with Bean Validation on the `Request`. Fields are named in
English; `@BindParam` and `@Parameter` keep the public names in Portuguese, and `PublishedNames` makes validation
errors point at the published name.

```java
public record DeputySpendingRequest(
        @BindParam("ano") @Parameter(name = "ano") @Min(2008) @Max(2100) Integer year,
        @BindParam("mes") @Parameter(name = "mes") @Min(1) @Max(12) Integer month,
        @BindParam("categoria") @Parameter(name = "categoria") @Min(1) Integer category,
        @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page,
        @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items
) {}
```

The mappers in `presentation/mapping` convert a `Request` into the input the service takes (an application DTO, a
use case's `Input` record or a read model's `Filter`) and the result into a `Response`. `application` never sees a
`Request` or a `Response`.

#### presentation/validation

`ErrorHandling` (`@RestControllerAdvice`) translates exceptions into Problem Details (section 5).
`InvalidParameterException` covers parameter combinations that annotations cannot express, such as a date range.

#### application/service

One service per feature (`DeputiesService`, `SpendingService`, `VotingEventsService`, `AnalysisService`,
`SynchronizationService`, `AccountsService`...). It is the application's facade:

- defines the **transaction** (reads: `@Transactional(readOnly = true, timeout = 10)`);
- applies **caching** with `@Cacheable` where results are stable between data loads;
- chooses and calls the use case, chaining more than one when the operation requires it.

- **Must not:** contain the steps of the operation (they belong to the use case) or know `Request`/`Response`.

#### application/usecases

`contracts` holds `Usecase<E, S>`; `cases` holds one `@Component` per operation, grouped by feature. Names follow
**verb + object + `Usecase`**: `FindDeputySpendingUsecase`, `CompareDeputiesUsecase`, `SyncPartiesUsecase`.

```java
public interface Usecase<E, S> {
    S execute(E entry);
}

@Component
public class FindDeputySpendingUsecase implements Usecase<DeputySpendingFilterDTO, DeputySpendingResultDTO> {

    @Override
    public DeputySpendingResultDTO execute(DeputySpendingFilterDTO filter) {
        DeputySummary deputy = deputies.findByChamberId(filter.chamberId())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", filter.chamberId()));
        Page<Expense> page = expenses.list(filter.toCriterion(deputy.id()));
        Map<Integer, CategoryStatistics> statistics = summaries.statistics(filter.year());
        List<AssessedExpense> evaluated = SpendingAssessment.evaluate(page.items(), statistics);
        return new DeputySpendingResultDTO(deputy, /* year, totals, median... */ evaluated);
    }
}
```

- **Must not:** know HTTP, JPA or Spring Data. Data comes only through `core` ports.

#### application/mapping

`AllowanceRawMapper` (allowance file) and `LegislativeProposalApiMapper` (on-demand proposal) convert Chamber
`Raw` records into `core` models in Java. Each has a `VERSION` constant, stored in `controle.carga.versao_mapeamento`;
the bulk-file SQL scripts share `ChamberFile.SCRIPTS_VERSION`. Increment the version when a conversion rule changes:
validation only compares a load with previous loads of the same version.

#### core

- **`model`**: `DeputySummary`, `Party`, `RollCallVote`, `Expense`, `Page<T>`...; `model/query` holds the read
  models of the searches (`VotingEventQueries.Filter`, `VotingEventQueries.Listing`...).
- **`rule`**: calculations and policies (`AgreementMatrix`, `VotingCohesion`, `SpendingAssessment`,
  `OutlierDetection`, `DataLoadValidation`, `PasswordPolicy`...).
- **`port`**: write-side ports (`DeputyPort`, `ExpensePort`, `DataLoadPort`...), search ports in `port/query`
  (`VotingEventQueryPort`...) and account ports in `port/account`.
- **`exception`**: `ResourceNotFoundException`, `InvalidDataException`, `LimitExceededException`...

#### repository

JPA covers four small tables with per-entity operations (deputy, party, legislative term, data load). Everything
else uses `JdbcClient` with only the columns it needs: the search adapters in `adapter/query` map rows straight into
the `core` read models, and loads use `COPY` into a temporary table followed by an `INSERT ... SELECT` that resolves
ids set-based (`FileImportAdapter`, `ExpenseAdapter`).

#### infrastructure/chamber

`ChamberConfig`, `ChamberHttpClient`, one client per API section and the `Raw` DTOs; `ChamberProbe` feeds the source
status notice. In `chamber/files`, the bulk file download (resume and SHA-256) and the allowance file reader.
Application code uses it only in synchronization.

#### Internal routes (/interno)

Routes called only by the site's server (HTTP Basic, role `INTERNO`), outside the public documentation:

- `InternalApi`: visit and file-access recording, and the sitemap index (10,000 ids per page, which the public
  listings, capped at 50, do not allow).
- `InternalAccountApi` (`/interno/conta/*`, only with `nexopublico.contas.habilitado=true`): registration and
  confirmation, sign-in, sessions, profile, password recovery, email change, deletion, data export, followed items
  (`/seguir`, `/deixar-de-seguir`, `/seguimentos`), API keys (`/chaves`, `/chaves/criar`, `/chaves/revogar`) and key
  usage (`/uso`). All are POST with a JSON body, and the session token goes in the body, never in the URL. The
  browser never calls these routes: the site keeps the token in the `__Host-nexo_sessao` cookie (HttpOnly) and
  forwards it. Account data lives in the `conta` schema, apart from the Chamber's data.

`/seguimentos` returns each followed item with its news of the last 30 days, at most 10 per item
(`ListFollowsUsecase`, `NewsPort`); there are no alert emails.

### 3.4 Naming conventions

| Type | Suffix | Package | Example |
|---|---|---|---|
| Endpoint interface | `Api` | `presentation/api` | `DeputiesApi` |
| Controller | `Controller` | `presentation/controller` | `DeputiesController` |
| HTTP parameters | `Request` | `presentation/request` | `DeputySpendingRequest` |
| HTTP response | `Response` | `presentation/response` | `DeputySpendingResponse` |
| Application input / output | `FilterDTO` / `ResultDTO` | `application/dto` | `DeputySpendingFilterDTO` |
| HTTP mapper | `Mapper` | `presentation/mapping` | `DeputySpendingMapper` |
| Chamber mapper | `RawMapper` / `ApiMapper` | `application/mapping` | `AllowanceRawMapper` |
| Service | `Service` | `application/service` | `DeputiesService` |
| Use case | `Usecase` | `application/usecases/cases/<feature>` | `FindDeputySpendingUsecase` |
| Port | `Port` / `QueryPort` | `core/port`, `core/port/query` | `ExpensePort` |
| Port adapter | `Adapter` / `QueryAdapter` | `repository/adapter`, `repository/adapter/query` | `ExpenseAdapter` |
| JPA entity | `Entity` | `repository/entity` | `DeputyEntity` |
| Spring Data repository | `JpaRepository` | `repository/jpa` | `DeputyJpaRepository` |
| Chamber DTO | `Raw` | `infrastructure/chamber/dto` | `VotacoesRaw` |

### 3.5 Code comments

The backend follows NexoDoc, the comment standard shared with the frontend:
[`frontend/docs/padrao-documentacao.md`](../../frontend/docs/padrao-documentacao.md), section 6.
`DocumentationConventionTest` enforces it.

---

## 4. Flows

The read flow and the synchronization flow are independent and meet only in the database.

### 4.1 Read: a visitor searches

Example: `GET /api/deputados/204554/gastos?ano=2024&pagina=1`

```mermaid
sequenceDiagram
    autonumber
    participant H as HTTP client
    participant C as DeputiesController
    participant M as DeputySpendingMapper
    participant S as DeputiesService
    participant U as FindDeputySpendingUsecase
    participant R as core/rule
    participant P as Ports (repository/adapter)
    participant DB as Postgres

    H->>C: GET /api/deputados/204554/gastos?...
    Note over C: Bean Validation on DeputySpendingRequest
    C->>M: toDto(id, request)
    M-->>C: DeputySpendingFilterDTO
    C->>S: spending(filter)
    Note over S: @Cacheable("deputado-gastos"), read-only transaction
    S->>U: execute(filter)
    U->>P: deputies.findByChamberId(id)
    P->>DB: SELECT core.deputado
    U->>P: expenses.totalsByCategory / list(criterion)
    P->>DB: SELECT leitura.gasto_mensal, core.despesa (filtered, paginated)
    U->>P: summaries.statistics(year)
    P->>DB: SELECT leitura.estatistica_categoria
    U->>R: SpendingAssessment.evaluate(expenses, statistics)
    R-->>U: List<AssessedExpense>
    U-->>S: DeputySpendingResultDTO
    S-->>C: DeputySpendingResultDTO
    C->>M: toResponse(result)
    M-->>C: DeputySpendingResponse
    C-->>H: 200 OK + JSON
```

Rules of the read flow:

- It reads only our database.
- Expensive aggregates come ready-made from the `leitura` schema; they are not recalculated per request.
- Pagination is bounded: 20 items by default, at most 50.

### 4.2 Synchronization: bulk files, scheduled or on demand

The Chamber publishes bulk files (CSV) and regenerates the current year's files every day. Loading the history and
the daily synchronization are therefore **the same flow**: download the file, compare its hash with the last
completed load and, if it changed, import it. The API is used only where there is no file, or for a single item.

| Data | Source | When |
|---|---|---|
| Legislative terms, parties | API | weekly (Sunday 04:00), reference data |
| Deputies and history, legislative bodies and members, parliamentary fronts and members | single files (bodies' members per term) | weekly, reference data |
| Proposals (authors, topics, processing steps), events (bodies, attendance), voting events (votes, caucus guidance, objects, proposals) | per-year files | daily (05:30): the current year and, in January, the previous one |
| Parliamentary allowance (CEAP) expenses | annual zip | with the year |
| A requested proposal that is not in the database | API | on-demand queue, every 15 s |

Example: the daily load of a year.

```mermaid
sequenceDiagram
    autonumber
    participant J as DataLoadScheduler
    participant S as SynchronizationService
    participant Y as LoadYearUsecase
    participant U as LoadFileUsecase
    participant K as ChamberFilesClient
    participant P as Ports (DataLoadPort, FileImportPort)
    participant DB as Postgres

    J->>S: waitingForLock(3 h, loadYear(2026))
    S->>Y: execute(2026)
    loop each file of the year (ChamberFile order)
        Y->>U: execute(file, 2026)
        U->>K: download(url)
        K-->>U: local file + SHA-256
        U->>P: loads.lastCompleted(resource, url)
        alt same hash as the last completed load
            U-->>Y: SEM_MUDANCAS
        else new file
            U->>P: loads.start(...)
            P->>DB: INSERT controle.carga (own transaction)
            U->>P: fileImport.importFile(...)
            P->>DB: COPY into a temp table, validate, run carga/{resource}.sql
            U->>P: loads.complete(...) or loads.reject(...)
        end
    end
    Y->>Y: expenses (LoadYearExpensesUsecase); summaries if anything changed
    S->>S: dataset exports for the year (section 4.3)
    S->>S: clear the Caffeine caches and purge the Cloudflare cache
```

Rules of the synchronization flow:

- **Traceability.** Every run creates a row in `controle.carga` (source, resource, origin URL, API and mapping
  versions, period, hash, row counts, status). Root entities keep `carga_id`.
- **Set-based conversion.** The CSV goes raw into a temporary table and `resources/carga/{resource}.sql` converts
  everything at once (URI→id with `core.id_da_uri`, acronym→id, text→type). The API and the allowance file are
  converted in Java by the mappers of section 3.3.
- **Validation before replacing data** (`DataLoadValidation`). A file missing columns the script uses, empty, with
  fewer than half the previous load's rows, or whose conversion drops far more rows than before is rejected: the
  transaction rolls back, the load is recorded as `RECUSADA` and the database keeps the last good data.
- **Transactions per step.** `controle.carga` rows are written in their own transaction (`REQUIRES_NEW`), so a
  failure is still recorded as `FALHOU`. Each import is one transaction.
- **Unchanged file, load skipped.** The raw file stays on disk (`nexopublico.arquivos.diretorio-bruto`), outside the
  database, so it can be reprocessed without downloading again.
- **Summaries.** After the files, only the affected year's `leitura` summaries are recalculated. Roll-call
  attendance uses as its denominator the Plenary roll-call votes held while the deputy was in office
  (`core.deputado_mandato`). The Chamber's history sometimes leaves a mandate open as "Exercício" after the deputy
  leaves, so a year with no vote and no meeting attendance at all is left out of the denominator
  (`ActivitySummaryAdapter`).
- **Voting outcome** (`APROVADA`, `REJEITADA`, `TEXTO_MANTIDO`, `TEXTO_SUPRIMIDO` or null) is derived, not stored:
  the approval reported by the Chamber or, without it, the description ("Mantido o texto"...). The rule lives in
  `core.model.VotingOutcome` and again in SQL for the filter (`VotingEventQueryAdapter.RESULT`); an integration test
  checks that both agree.
- **One bulk load at a time.** `SynchronizationService` holds a `ReentrantLock`. Admin calls fail at once with 409
  when it is taken; scheduled jobs wait up to 3 hours. The admin panel queue (`DataLoadQueue`) runs its tasks one at
  a time on a single thread.
- **Caches after a load.** Only a load that wrote data (or failed midway) clears the Caffeine caches and purges the
  Cloudflare cache, still inside the lock.
- **On demand.** When someone opens a proposal that is not in the database, `FindLegislativeProposalUsecase`
  records it in `controle.fila_sob_demanda` (deduplicated; at most 200 pending and a per-client hourly quota) and
  the API responds 202 with `Retry-After`.
  `QueueProcessing` fetches it from the Chamber API outside the bulk lock and stores it with a `SOB_DEMANDA` load.

### 4.3 Downloadable dataset

At the end of a load that wrote data, still inside the lock, `SynchronizationService` asks `DatasetExportService`
to regenerate the year's files. For each `ExportDataset`, `DatasetExportAdapter` runs
`resources/exportacao/{dataset}.sql` with `COPY ... TO STDOUT`; `GenerateDatasetExportsUsecase` compresses it with
gzip, computes the SHA-256 of the compressed file, publishes it by atomic rename (`DiskExportStorage`), records it in
`controle.exportacao` and only then deletes the previous version. A failing dataset is logged and keeps its previous
version; the load is not undone. Each dataset's dictionary sits next to its SQL (`{dataset}.json`), and a test checks
that the CSV header matches it.

`DataApi` serves the catalog, the Frictionless data package and the files, straight from disk (`Resource`, with
Range and ETag = SHA-256). Details in [`spec-circulacao.md`](spec-circulacao.md), F4.

### 4.4 Scheduled jobs

| Job | When | Enabled by |
|---|---|---|
| `DataLoadScheduler` | daily 05:30 (year files) and Sunday 04:00 (reference data), Brasília time | `NEXO_AGENDAMENTO=true` |
| `DataRepair`: loads terms and years the database should have and does not (`DataCoverage`), with growing backoff on failures | every 2 min | `NEXO_AGENDAMENTO=true` |
| `QueueProcessing`: on-demand queue; old requests deleted daily at 04:15 | every 15 s | on by default (`NEXO_FILA`) |
| `PeriodicSourceCheck`: Chamber API and file portal availability, for the site notice | every 5 min | on by default (`NEXO_VERIFICACAO`) |
| `DatasetExportRepair`: regenerates dataset files missing from disk | every 6 h | on by default |
| `AccountCleanup`: account data retention | daily 04:30 | accounts enabled |
| `CacheWarmUp`: computes the proximity map and the outlier lab once after boot | at startup | on by default (`NEXO_AQUECIMENTO_CACHES`) |
| `VisitCounter`, `ApiKeyUsageCounter`: write counts kept in memory | every 15 s / 60 s | always |

The scheduler has four threads (`spring.task.scheduling.pool.size`), so a load that holds one for hours does not
stop the queue, the source check or the counters.

---

## 5. Errors and limits

Exceptions originate in `core` or `application` and become HTTP responses only in `ErrorHandling`. The body follows
Problem Details (RFC 9457).

| Situation | Exception | HTTP |
|---|---|---|
| Invalid parameter | Bean Validation / `InvalidParameterException` | 400 |
| Resource not found, or a followed item or key of another account | `ResourceNotFoundException` | 404 |
| Proposal requested from the Chamber, not loaded yet | `DataBeingLoadedException` | 202, `Retry-After` |
| Bulk load triggered while another runs (`/admin`) | `SynchronizationService.DataLoadInProgressException` | 409 |
| Request rate above the bucket | (`RateLimitFilter`) | 429, `Retry-After`, `"limite": "requisicoes"` |
| A per-client quota in a use case (on-demand proposals, dataset downloads, account actions) | `LimitExceededException` | 429, `Retry-After`, `"limite": "cota"` |
| Query over its transaction timeout | `QueryTimeoutException` / `TransactionTimedOutException` | 503, `Retry-After` |
| No free heavy-query slot; on-demand queue full; code email above the daily cap or failed | `ServiceBusyException` | 503, `Retry-After` |
| Invalid account data (short or leaked password, malformed email) | `InvalidDataException` | 400 |
| Wrong, expired or exhausted verification code | `InvalidCodeException` | 400 |
| Wrong email or password; unknown or expired session | `InvalidCredentialsException` | 401, same message for an unknown account |
| Unknown or revoked key in `X-Nexo-Chave` | (`RateLimitFilter`) | 401, after spending a token from the IP's bucket |
| Unexpected error | any other | 500, without internal details |

Request handling, in filter order: `RequestIdFilter` (correlation id), `ApiKeyFilter` (only with accounts),
`RateLimitFilter`, `CacheHttpFilter`, then Spring Security.

- **Security.** `GET`/`HEAD` on `/api/**` and the OpenAPI pages are public; `/admin/**` requires HTTP Basic with role
  `ADMIN` and `/interno/**` with role `INTERNO`, each user created only when its password is set; anything else is
  denied. Stateless: no session, no cookies, no CSRF.
- **Rate limit.** A token bucket per IP (IPv6 per /64) on `/api/**`: 120 per minute, bursts of 40
  (`NEXO_LIMITE_POR_MINUTO`, `NEXO_LIMITE_RAJADA`). A valid personal key gets its own bucket (600/100). The site's
  server authenticates with the internal password and passes the visitor's IP, so each visitor keeps their own
  bucket. In memory, per instance.
- **Heavy queries.** `HeavyQueries` lets at most 2 analyses compute at once (`nexopublico.pesadas.simultaneas`) and
  takes the slot before opening the transaction, so waiting requests hold no connection; with no slot within 2 s the
  response is 503. With the 10-connection pool, the rest of the site keeps working.
- **Caches.** Caffeine caches with a size cap per cache and a 24 h expiry as a fallback (`CacheConfig`);
  `sync = true` on the analyses collapses identical concurrent requests. `CacheHttpFilter` sets `Cache-Control` per
  route.

---

## 6. Checklist for a new endpoint

1. Interface in `presentation/api` with route and documentation.
2. `XRequest` with validation and `XResponse` in `presentation`.
3. Input and output: an application DTO, a use case `Input` record or a `core/model/query` read model.
4. Mapper in `presentation/mapping` (Request→input, result→Response).
5. Use case in `application/usecases/cases/<feature>`, implementing `Usecase<E, S>`.
6. Method in the feature's service, with a transaction (and `@Cacheable` if the result is stable between loads; add
   the cache and its size cap to `CacheConfig`).
7. New rules in `core/rule`, with a pure unit test.
8. Port in `core/port` (if it does not exist yet) and adapter in `repository/adapter`.
9. Controller implementing the interface.
10. Tests: unit test of the use case (mocked ports) and integration test of the endpoint (subclass of
    `IntegrationTest`, section 7).

---

## 7. Tests and running locally

Nothing requires Docker or internet access, except the tests tagged `camara`.

| Type | How | Command |
|---|---|---|
| Unit | `core` rules and use cases with mocked ports | `./mvnw test` |
| Integration | Subclasses of `IntegrationTest`: the whole application with MockMvc | `./mvnw test` |
| Compatibility | Applied migrations unchanged, HTTP contract, codes already stored in the database | `./mvnw test` |
| Real Chamber API | `ChamberClientsTest` (`@Tag("camara")`) | `./mvnw test -Dgroups=camara -DexcludedGroups=` |

Integration tests run against a **real embedded Postgres 18** (`EmbeddedPostgresDatabase`, zonky binaries from
Maven, with `pg_trgm` and `unaccent`). Each Spring context gets a fresh database, Flyway applies the migrations and
`TestDataLoad` loads a **fictitious** dataset:

- reference data, proposals, events and voting events via SQL (`src/test/resources/fixtures/base.sql`);
- parliamentary fronts and expenses through the **real ingestion path** (download, hash, `COPY`, scripts),
  downloading from `ChamberFileServer`, a local HTTP server that serves `src/test/resources/arquivos-camara`;
- activity summaries through the real recalculation.

Tests with the same configuration share the context and the database, so they must not modify the data.

**Local app without Docker:** `./mvnw spring-boot:test-run` starts the application with embedded Postgres on port
55432. The data stays between runs in `~/.local/share/nexopublico` (`NEXO_DIRETORIO_DADOS` changes it). To load data,
set `NEXO_ADMIN_PASSWORD` and follow [`cargas.md`](cargas.md). The API documentation is at `/swagger-ui.html`.

**Accounts locally:** `docker compose up -d mailpit` starts Mailpit, an SMTP server that keeps emails instead of
delivering them (inbox at http://localhost:18025, where the verification codes appear). On Windows, `dev.ps1` sets
these variables; elsewhere:

| Variable | Local value |
|---|---|
| `NEXO_CONTAS` | `true` |
| `NEXO_SEGREDO_CODIGOS` | any text with 32 or more characters (`openssl rand -hex 32`) |
| `NEXO_SITE_URL` | address of the local frontend (`http://localhost:5173`) |
| `NEXO_SMTP_HOST` / `NEXO_SMTP_PORTA` | `localhost` / `1025` (`mailpit` / `1025` from a container on the same network) |
| `NEXO_SMTP_AUTENTICAR` / `NEXO_SMTP_STARTTLS` | `false` / `false` |
| `NEXO_INTERNO_SENHA` | any value, the same in the frontend |

The frontend needs `NEXO_CONTAS=true`, `NEXO_SITE_URL` (its own address, for the forms' origin check) and the same
`NEXO_INTERNO_SENHA`. Legal requirements for accounts: [`conformidade-legal.md`](conformidade-legal.md).
