# NexoPúblico — backend goals and architecture

This document defines **what the project is for**, **the contract of each layer** and **how a request
travels through the architecture**. It is the reference for writing new code: when in doubt about where
something belongs, the answer is here.

Related documents:

- [`camara-api-er.md`](camara-api-er.md): how the Chamber API organizes its data.
- `relatorio-api-camara-modelagem.pdf`: research on the API and the proposed data model.
- `relatorio-filtros-e-metricas.pdf`: filters and metrics the application offers.
- [`spec-circulacao.md`](spec-circulacao.md): previews, citation, sitemap, downloadable dataset, embeddable
  charts, feeds and visit origin.
- [`spec-contas-ia-infra.md`](spec-contas-ia-infra.md): accounts, email alerts, API key and the lowest-cost
  infrastructure (proposal). Its AI reports chapter was removed from the product on 2026-11-29.

---

## 1. Project goals

### 1.1 The product

**NexoPúblico** turns the open data of Brazil's Chamber of Deputies (Câmara dos Deputados) into searches and
metrics that are easy to understand: how much each deputy spends, how they vote, what they propose and how
bills move forward. Anyone can search with filters (deputy, party, state (UF), topic, period, text) and every
number comes with an explanation of how it was calculated.

### 1.2 The portfolio

The project is also the technical showcase of a backend developer. Therefore:

- **It must really work and be open:** whoever evaluates it must be able to use the application in a
  few clicks, without signing up.
- **It must show engineering decisions, not just code:** a layered architecture with clear
  contracts, a data model designed for querying, ingestion of public data at volume, efficient
  numerical analysis and traceability of every piece of data back to its source.
- **It must be explainable:** the "Sobre o projeto" (About the project) page and this `docs/` folder explain
  the reason behind each choice.

### 1.3 What it demonstrates

| Skill | Where it appears |
|---|---|
| Layered architecture with controlled dependencies | Sections 3 and 4 of this document |
| Integration with an external API | `infrastructure/chamber`: DTOs for the 79 endpoints, clients, tests against the real API |
| Data ingestion at volume | The Chamber's annual files via `COPY` + SQL scripts; daily reload of the current year, skipped by hash when nothing changed (section 4.2) |
| Modeling for querying | `controle` / `core` / `leitura` schemas, integer keys, partitions, summaries |
| Numerical processing | In-memory vote matrix (proximity, party loyalty, cohesion) |
| Secure public API | Validation, rate limiting, timeouts, bounded pagination, OpenAPI documentation |
| Integration tests | Real embedded Postgres and the Chamber's files served locally: API and ingestion tested without Docker or internet (section 7) |

---

## 2. Principles

1. **The database is the application's source, not a cache.** The Chamber API only feeds the database. A
   visitor's search **never** calls the Chamber directly.
2. **Dependencies point inward.** `core` depends on nothing; whatever is outside depends on what is
   inside (section 3.2).
3. **Each layer has its own data format.** HTTP uses `Request`/`Response`, the application uses
   `DTO`, the domain uses `core` models, the database uses JPA entities, the Chamber uses `Raw`. Conversion
   between them is explicit, done by mappers.
4. **One use case = one class = one operation.** Each use case is a short pipeline of steps,
   testable in isolation.
5. **Business rules live in `core`, pure.** Calculations such as party loyalty, cohesion and "above the
   baseline" are functions without Spring, without a database and without HTTP.

---

## 3. Layers

### 3.1 Packages

```
br.dev.gfmachado.nexopublico
├── presentation            Inbound adapters (HTTP and scheduling)
│   ├── scheduling          Scheduled data loads and the on-demand queue consumer
│   ├── api                 Endpoint interfaces: routes + OpenAPI documentation
│   ├── controller          Implementations of the api interfaces
│   ├── mapping             HTTP conversions: Request→DTO and ResultDTO→Response
│   ├── request             XRequest: incoming parameters
│   ├── response            XResponse: returned JSON
│   └── validation          Custom validators and global error handling
├── application             Orchestration
│   ├── dto                 XDTO: input and output of services and use cases
│   ├── mapping             Conversions of external input: Chamber Raw→core model
│   ├── service             Facade per feature: transaction, cache, choice of use case
│   └── usecases
│       ├── contracts       Generic use case contract
│       └── cases           One class per use case, grouped by feature
├── core                    Pure domain
│   ├── model               Domain models (records and classes without framework annotations)
│   ├── rule                Rules and calculations (party loyalty, cohesion, outliers...)
│   ├── port                Interfaces the core needs (e.g. repositories)
│   └── exception           Domain exceptions
├── repository              Persistence (implements the core ports)
│   ├── entity              JPA entities
│   ├── jpa                 Spring Data repositories
│   ├── mapping             JPA entity ↔ core model
│   └── adapter             Implementations of the core ports
└── infrastructure          External integrations and technical configuration
    ├── chamber             Clients and Raw DTOs of the Chamber API (chamber/files: bulk annual files)
    ├── cache               In-memory cache of expensive reads (cleared at the end of each data load)
    ├── documentation       OpenAPI header (springdoc): /swagger-ui.html and /v3/api-docs
    ├── export              Downloadable dataset files on disk (atomic publication)
    ├── logging             Request correlation: X-Request-Id in the MDC of every log line and in the response
    └── security            Spring Security: public /api (GET), /admin and /interno with authentication; per-IP limit
```

### 3.2 Dependency rule

```mermaid
flowchart LR
    P[presentation] --> A[application]
    A --> C[core]
    R[repository] --> C
    A --> I[infrastructure/chamber]
    P -.-> C
```

| Layer | May depend on | May not depend on |
|---|---|---|
| `presentation` | `application`; `core` exceptions (to translate them into HTTP) | `repository`, `infrastructure` |
| `application` | `core`, `infrastructure/chamber` (only in the synchronization use cases) | `presentation`, `repository` (it uses the `core` ports) |
| `core` | nothing beyond the JDK | any other layer, Spring, JPA, Jackson |
| `repository` | `core` (implements the ports) | `application`, `presentation` |
| `infrastructure` | external libraries | `application`, `presentation`, `repository` |

`application` sees the database **only through the `core` ports**; Spring injects the implementations from
`repository/adapter`.

### 3.3 Contract of each layer

#### presentation/api

One interface per feature with the routes, parameters and OpenAPI documentation (springdoc generates the
Swagger UI from them). It has no logic. `@ParameterObject` makes each field of the `Request` appear as
a query param in the documentation.

```java
@Tag(name = "Deputados")
@RequestMapping("/api/deputados")
public interface DeputiesApi {

    @Operation(summary = "Gastos da cota parlamentar")
    @GetMapping("/{id}/gastos")
    DeputySpendingResponse spending(@PathVariable int id, @Valid @ParameterObject DeputySpendingRequest request);
}
```

#### presentation/controller

Implements the `api` interface. It does only three things: converts the `Request` into a `DTO`, calls the
service and converts the result into a `Response`.

```java
@RestController
public class DeputiesController implements DeputiesApi {

    private final DeputiesService service;
    private final DeputySpendingMapper mapper;

    @Override
    public DeputySpendingResponse spending(int id, DeputySpendingRequest request) {
        DeputySpendingFilterDTO filter = mapper.toDto(id, request);
        return mapper.toResponse(service.spending(filter));
    }
}
```

- **Must not:** contain business rules, access ports/repositories, build queries.

#### presentation/request and presentation/response

Immutable records that mirror the public HTTP contract. Declarative validation (Bean Validation) on the
`Request`. The `Response` is what the frontend consumes: it changes only with API versioning. Fields are named
in English; `@BindParam` (and `@Parameter` in the documentation) keeps the public parameter names in Portuguese.

```java
public record DeputySpendingRequest(
        @BindParam("ano") @Min(2008) @Max(2100) Integer year,
        @BindParam("mes") @Min(1) @Max(12) Integer month,
        @BindParam("categoria") @Min(1) Integer category,
        @BindParam("pagina") @Min(1) Integer page,
        @BindParam("itens") @Min(1) @Max(50) Integer items
) {}
```

#### presentation/validation

Custom validators (e.g. a valid date range, a year within the legislative term) and the
`@RestControllerAdvice` that translates exceptions into error responses (section 5).

#### application/dto

Records that are the input and output of services and use cases. They are independent of HTTP: the same DTO
serves a controller, a scheduled job or a test.

#### application/mapping

Explicit conversions, without business rules:

| Mapper | Package | Converts |
|---|---|---|
| `XMapper` (read) | `presentation/mapping` | `XRequest` → `XDTO`; `XResultDTO` → `XResponse` |
| `XRawMapper` (synchronization) | `application/mapping` | Chamber `*Raw` → `core` models (URI→id, acronym→id, text→numeric type) |

The HTTP mappers live in `presentation`, not in `application`: `application` must not know
`Request`/`Response` (rule in section 3.2). Every `XRawMapper` has a `VERSION` constant, stored in
`controle.carga.versao_mapeamento`; when you change a conversion rule, increment it.

#### application/service

One service per product feature (`DeputiesService`, `SpendingService`, `VotingEventsService`,
`LegislativeProposalsService`, `PartiesService`, `AnalysisService`, `SynchronizationService`). It is the
application's facade:

- defines the **transaction** (`@Transactional(readOnly = true)` for reads);
- applies **caching** where it makes sense;
- chooses and calls the use case; it may chain more than one when the operation requires it.

- **Must not:** contain the step-by-step of the operation (that belongs to the use case), know `Request`/`Response`.

#### application/usecases

`contracts` holds the generic contract; `cases` holds one class per operation, grouped by
feature.

```java
// usecases/contracts
public interface Usecase<E, S> {
    S execute(E entry);
}

// usecases/cases/deputies
@Component
public class FindDeputySpendingUsecase implements Usecase<DeputySpendingFilterDTO, DeputySpendingResultDTO> {

    private final DeputyPort deputies;
    private final ExpensePort expenses;
    private final SpendingSummaryPort summaries;

    @Override
    public DeputySpendingResultDTO execute(DeputySpendingFilterDTO filter) {
        DeputySummary deputy = deputies.findByChamberId(filter.chamberId())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", filter.chamberId()));
        Page<Expense> page = expenses.list(filter.toCriterion(deputy.id()));
        Map<Integer, CategoryStatistics> statistics = summaries.statistics(filter.year());
        List<AssessedExpense> evaluated = SpendingAssessment.evaluate(page.items(), statistics);   // core/rule
        return new DeputySpendingResultDTO(deputy, /* year, totals, median... */
                new Page<>(evaluated, page.page(), page.size(), page.total()));
    }
}
```

- Name in the format **verb + object + `Usecase`**: `FindDeputySpendingUsecase`,
  `CompareDeputiesUsecase`, `SyncPartiesUsecase`.
- **Must not:** know HTTP, JPA entities or Spring Data. It accesses data only through the `core` ports.

#### core

Pure domain, without framework annotations:

- **`model`**: `DeputySummary`, `Party`, `LegislativeTerm`, `RollCallVote`, `Expense`, `CompleteProposal`… and
  values (`Page<T>`).
- **`rule`**: calculations and rules (`VotingBehaviorCalculation`, `VotingCohesion`, `SpendingAssessment`, `AgreementMatrix`).
- **`port`**: interfaces the domain needs (`DeputyPort`, `ExpensePort`, `DataLoadPort`…).
- **`exception`**: `ResourceNotFoundException`, `InvalidDataException`…

#### repository

Implements the `core` ports with JPA:

- **`entity`**: JPA entities, mirroring the tables (`controle`, `core`, `leitura` schemas).
- **`jpa`**: Spring Data interfaces and queries (projections for lists and searches).
- **`mapping`**: entity ↔ `core` model.
- **`adapter`**: classes that implement the ports, using `jpa` + `mapping`.

**JPA or plain SQL?** JPA for small tables and per-entity operations (deputy, party, data load).
For large, partitioned tables (`despesa`, `voto`), the adapter uses `JdbcClient` with only the columns it
needs and, when loading, `COPY` into a temporary table followed by an `INSERT ... SELECT` that resolves
ids set-based. Example: `ExpenseAdapter` writes 232 thousand entries in a few seconds.

For lists and searches, the adapter can query **projections** (only the columns it needs) and
convert them straight into the `core` read model, without loading the whole entity.

#### Internal routes (/interno)

`InternalApi` serves only the site's server (HTTP Basic, role INTERNO), outside the public documentation:
recording visits and file accesses, and the index of detail pages for the sitemap (10,000 ids per
page, which the public listings, capped at 50, do not allow).

`InternalAccountApi` (`/interno/conta/*`, same credential, only with `nexopublico.contas.habilitado=true`) serves
the site's account pages: registration (with the profile: name, date of birth, state (UF) and usage profile, V10)
and confirmation, profile, sign-in, session, sign-out, sessions, password recovery, email
change, deletion and export; following (`/seguir`, `/deixar-de-seguir` and `/seguimentos`, the last with each
item's recent news; V12, V17); API keys (`/chaves`, `/chaves/criar`,
`/chaves/revogar`; V14). All are POST with a JSON body; the session token goes in the body, never in the URL. The
browser never talks to these routes: the site keeps the token in the `__Host-nexo_sessao` cookie (HttpOnly) and
sends it on each call. The data lives in the `conta` schema (V9), separate from the Chamber's data.

**Following (C2).** There are no alert e-mails (removed on 2026-11-29; migration V17). `/seguimentos` returns each
followed item with its news of the last 30 days, the 10 most recent per kind of fact (`ListFollowsUsecase`,
`NewsPort`), and the site shows them on the following page. The watermarks (`conta.seguimento.marca_*`) stay in the
table, unused for now.

**API key (C3).** `presentation/filter/ApiKeyFilter` checks `X-Nexo-Chave` through the application
(`ApiKeysService`, 1-minute cache) and leaves on the request either the key id or the rejected-key marker;
`RateLimitFilter` (infrastructure), which runs right after it, picks the key's bucket (`chave:id`,
`NEXO_LIMITE_CHAVE_POR_MINUTO`/`_RAJADA`, default 600/100) or responds 401. The two agree only on the attribute
names, with no dependency between the layers.

#### infrastructure/chamber

`ChamberConfig`, `ChamberHttpClient`, one client per section of the API and the `*Raw` DTOs; in `chamber/files`,
downloading the bulk files (with resume and SHA-256) and reading the allowance file. Used only by the
**synchronization** use cases.

### 3.4 Naming conventions

| Type | Suffix | Package | Example |
|---|---|---|---|
| Endpoint interface | `Api` | `presentation/api` | `DeputiesApi` |
| Controller | `Controller` | `presentation/controller` | `DeputiesController` |
| HTTP parameters | `Request` | `presentation/request` | `DeputySpendingRequest` |
| HTTP response | `Response` | `presentation/response` | `DeputySpendingResponse` |
| Application input | `FilterDTO` / `DTO` | `application/dto` | `DeputySpendingFilterDTO` |
| Application output | `ResultDTO` | `application/dto` | `DeputySpendingResultDTO` |
| HTTP mapper | `Mapper` | `presentation/mapping` | `DeputySpendingMapper` |
| External-source mapper | `RawMapper` | `application/mapping` | `AllowanceRawMapper` |
| Service | `Service` | `application/service` | `DeputiesService` |
| Use case | `Usecase` | `application/usecases/cases/<feature>` | `FindDeputySpendingUsecase` |
| Port | `Port` | `core/port` | `ExpensePort` |
| JPA entity | `Entity` | `repository/entity` | `DeputyEntity` |
| Spring Data repository | `JpaRepository` | `repository/jpa` | `DeputyJpaRepository` |
| Port adapter | `Adapter` | `repository/adapter` | `ExpenseAdapter` |
| Chamber DTO | `Raw` | `infrastructure/chamber/dto` | `VotacoesRaw` |

### 3.5 Code comments (NexoDoc)

The project's comment standard, shared with the frontend (`nexopublico-frontend/docs/padrao-documentacao.md`):

- **Two forms only.** Javadoc (`/** */`) right above the declaration it documents; `//` on its own line right above
  the step it explains. No comment at the end of a code line and no `/* */` block.
- **Every top-level type has a Javadoc** whose first sentence summarizes its role. Methods are documented when the
  name and types do not say enough (preconditions, units, `null`, side effects, thread safety).
- **Standard tags** with the same meaning as in the frontend: `@param`, `@return`, `@throws`, `@see`, `{@link}`;
  `@implNote` for an implementation decision. Thread safety goes in the description ("Thread safety: …").

`DocumentationConventionTest` enforces the forms in `src/main/java` and `src/test/java` and the type Javadoc in
`src/main/java`; its scanner skips string literals, char literals and text blocks.

---

## 4. Flows

The application has **two independent flows**. They meet only in the database.

### 4.1 Read: the visitor searches

Example: `GET /api/deputados/204554/gastos?ano=2024&categoria=COMBUSTIVEL&pagina=1`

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
    Note over S: @Transactional(readOnly = true)
    S->>U: execute(filter)
    U->>P: deputies.findByChamberId(id)
    P->>DB: SELECT core.deputado
    U->>P: expenses.list(criterion)
    P->>DB: SELECT core.despesa (filtered, paginated)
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

The shape of the data at each step:

```
DeputySpendingRequest → DeputySpendingFilterDTO → [DeputySummary, Page<Expense>, category statistics]
  → List<AssessedExpense> → DeputySpendingResultDTO → DeputySpendingResponse
```

Rules of the read flow:

- It reads only our database. **No calls to the Chamber.**
- Expensive aggregates come ready-made from the tables in the `leitura` schema; they are not recalculated per request.
- Pagination is always bounded (maximum of 50 items).

### 4.2 Synchronization: bulk files, scheduled or on demand

The Chamber publishes bulk files (CSV) and regenerates the current year's files every day. That is why loading
the history and the daily synchronization are **the same flow**: download the file, compare the hash and, if it
changed, import it. The API is used only where there is no file, or for a single item.

| Data | Source | When |
|---|---|---|
| Legislative terms and parties | API | reference data: weekly (Sunday) |
| Deputies and history, legislative bodies and members, parliamentary fronts and members | single files | reference data: weekly |
| Legislative proposals (authors, topics, processing steps), events (bodies, attendance), voting events (votes, caucus guidance, objects) | per-year files | current year: daily; in January, also the previous year |
| Parliamentary expense allowance (CEAP) expenses | annual file (zip) | together with the year |
| Requested proposal that did not come in the loads | API | on-demand queue, every 15 s |

Example: the daily load of one of the year's files (`LoadYearUsecase` repeats this for each file).

```mermaid
sequenceDiagram
    autonumber
    participant J as DataLoadScheduler (cron)
    participant S as SynchronizationService
    participant U as LoadFileUsecase
    participant K as ChamberFilesClient
    participant P as Ports (DataLoadPort, FileImportPort)
    participant DB as Postgres

    J->>S: loadYear(2026)
    S->>U: execute(VOTACOES, 2026)
    U->>K: download(url)
    K-->>U: local file + SHA-256
    U->>P: loads.lastCompleted(resource, url)
    alt same hash as the last completed load
        U-->>S: SEM_MUDANCAS (nothing is rewritten)
    else new file
        U->>P: loads.start(ARQUIVO_ANUAL, resource, url, hash...)
        P->>DB: INSERT controle.carga (own transaction)
        U->>P: fileImport.importFile(resource, csv)
        P->>DB: CREATE TEMP TABLE stg + COPY stg FROM STDIN
        P->>DB: carga/votacoes.sql: INSERT ... SELECT with ids resolved set-based
        U->>P: loads.complete(rowsRead, rowsWritten)
    end
    S->>S: the year's expenses (if anything changed, RecalculateYearSummariesUsecase)
    S->>S: clears the read caches
```

Rules of the synchronization flow:

- Every run creates a row in `controle.carga` (source, resource, origin, API version, mapping
  version, period, hash, counts, status). Root entities receive `carga_id`.
- **Set-based conversion:** for files, the CSV goes raw into the temporary table and the script
  `resources/carga/{resource}.sql` converts everything at once (URI→id with `core.id_da_uri`, acronym→id, text→type).
  For the API and the allowance file, conversion is done in Java by the `XRawMapper`s.
- At the end, it recalculates only the summaries of the affected year (`leitura.*`). Roll-call attendance uses as
  its denominator the Plenary roll-call voting events held during the mandate in office (`core.deputado_mandato`).
  The Chamber's history sometimes leaves the last mandate open as "Exercício" (in office) after the deputy leaves
  (e.g. resigning to become a mayor); that is why a year with no votes and no meeting attendance at all is removed
  from the denominator (`ActivitySummaryAdapter.recalculateAttendanceAndOutput`).
- Voting outcome (`resultado`: `APROVADA`, `REJEITADA`, `TEXTO_MANTIDO`, `TEXTO_SUPRIMIDO` or null): the
  approval reported by the Chamber; without it (separate-vote requests, text votes), the description ("Mantido o
  texto", "Suprimido o texto"...). Rule in `core.model.VotingOutcome`, repeated in SQL for the filter
  (`VotingEventQueryAdapter.RESULT`); an integration test checks that the two agree.
- **Transactions per step:** the record in `controle.carga` uses its own transaction (`REQUIRES_NEW`), so
  that a failure is recorded as `FALHOU`. Each write step (replacing the data, recalculating
  summaries) is atomic, and the data load only becomes `CONCLUIDA` after all of them.
- **One data load at a time:** `SynchronizationService` holds a lock; a second load gets 409.
- **Same file, load skipped:** if the SHA-256 of the downloaded file equals that of the last completed
  load from the same URL, nothing is rewritten. The raw file stays on disk (`nexopublico.arquivos.diretorio-bruto`),
  outside the database, so it can be reprocessed without downloading again.
- **Triggering:** scheduled (`DataLoadScheduler`, enabled by `NEXO_AGENDAMENTO=true`) or manual
  (`/admin/cargas`, with authentication).
- **On demand:** when someone opens a proposal that is not in the database, `FindLegislativeProposalUsecase`
  records the request in `controle.fila_sob_demanda` and the API responds 202 with `Retry-After`. The consumer
  (`QueueProcessing`) fetches the proposal from the Chamber API and stores it, with a `SOB_DEMANDA` data load.

### 4.3 Downloadable dataset

At the end of a data load that wrote data (`loadYear`, `loadExpenses`, `recalculateSummaries`), inside the same
lock, `SynchronizationService` calls `GenerateDatasetExportsUsecase` for the year. For each dataset
(`ExportDataset`), `DatasetExportAdapter` runs `resources/exportacao/{dataset}.sql` with
`COPY ... TO STDOUT`; the use case compresses it with gzip, calculates the SHA-256 of the compressed file,
publishes it by atomic rename (`DiskExportStorage`), records it in `controle.exportacao` and only then deletes the
previous version. A failure in one dataset is logged and keeps the previous version published; the data load is
not undone. Each dataset's dictionary sits next to its SQL (`{dataset}.json`), and a test checks that the CSV
header matches the dictionary's columns.

`DataApi` serves the catalog, the data package (Frictionless) and the files. The files are served straight from
disk (`Resource`, with Range and ETag = SHA-256) and bypass `CacheHttpFilter`, which would hold the whole body in
memory. Details in [`spec-circulacao.md`](spec-circulacao.md), F4.

---

## 5. Errors

Exceptions originate in `core` (or in `application`) and are translated into HTTP **only** in the
`@RestControllerAdvice` of `presentation/validation`. The body follows the Problem Details standard
(RFC 9457).

| Situation | Exception | HTTP |
|---|---|---|
| Invalid parameter | `MethodArgumentNotValidException` / validation | 400 |
| Resource not found in the database | `ResourceNotFoundException` | 404 |
| Data still being loaded (on demand) | `DataBeingLoadedException` | 202, with `Retry-After` |
| Data load triggered while another is running (`/admin`) | `DataLoadInProgressException` | 409 |
| Request limit | (rate-limit filter) | 429, with `Retry-After` and `"limite": "requisicoes"` |
| A use case's quota (proposals requested from the Chamber, dataset downloads) | `LimitExceededException` | 429, with `Retry-After` and `"limite": "cota"` |
| Query exceeded the time limit | `QueryTimeoutException`: the read transaction's `timeout` cancels the statement in the database | 503, with `Retry-After` |
| Invalid account data (short or leaked password, malformed email) | `InvalidDataException` | 400, with `erros` |
| Wrong, expired or exhausted verification code | `InvalidCodeException` | 400 |
| Wrong email or password; nonexistent or expired session | `InvalidCredentialsException` | 401, same message for a nonexistent account |
| Code sending above the daily email cap, or failed | `ServiceBusyException` (`AccountMail`) | 503, with `Retry-After` |
| Nonexistent or revoked API key in `X-Nexo-Chave` | (rate-limit filter) | 401; consumes one token from the IP's bucket |
| Followed item, report or key that does not exist or belongs to another account | `ResourceNotFoundException` | 404 |
| Unexpected error | any other | 500, without internal details |

---

## 6. Checklist for a new endpoint

1. Interface in `presentation/api` with route and documentation.
2. `XRequest` with validation and `XResponse` in `presentation`.
3. `XFilterDTO` and `XResultDTO` in `application/dto`.
4. `XMapper` in `presentation/mapping` (Request→DTO, DTO→Response).
5. Use case in `application/usecases/cases/<feature>`, implementing `Usecase<E, S>`.
6. Method in the feature's service, with a transaction.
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
| Unit | `core` rules and use cases with mocked ports | `mvnw test` |
| Integration | Subclasses of `IntegrationTest`: the whole application with MockMvc | `mvnw test` |
| Real Chamber API | `ChamberClientsTest` (`@Tag("camara")`, needs internet) | `mvnw test -Dgroups=camara -DexcludedGroups=` |

Integration tests run against a **real, embedded Postgres 18** (`EmbeddedPostgresDatabase`, zonky binaries
downloaded by Maven, with `pg_trgm` and `unaccent`). Each Spring context gets a fresh database,
Flyway applies the migrations and `TestDataLoad` loads a **fictitious** dataset:

- reference data, proposals, events and voting events via SQL (`src/test/resources/fixtures/base.sql`);
- parliamentary fronts and expenses through the **real ingestion path** (download, hash, `COPY`, scripts and
  summaries), downloading from `ChamberFileServer`, a local HTTP server that serves `src/test/resources/arquivos-camara`
  in place of the Chamber's servers.

Tests with the same configuration share the context and the database; that is why they do not modify the data.

**Local app without Docker:** `mvnw spring-boot:test-run` starts the application with embedded Postgres on port
55432, with the data kept between runs in `%TEMP%/nexopublico/pgdata` (`$TMPDIR` outside Windows).
To load data, set `NEXO_ADMIN_PASSWORD` and call `/admin/cargas` (reference data, then each year).
The API documentation is at `/swagger-ui.html`.

**Accounts when running locally:** `docker compose up -d mailpit` starts Mailpit, a test SMTP server that
keeps emails instead of delivering them; the inbox is at http://localhost:18025, where the
verification codes appear. The application needs:

| Variable | Local value |
|---|---|
| `NEXO_CONTAS` | `true` |
| `NEXO_SEGREDO_CODIGOS` | any text with 32 or more characters (`openssl rand -hex 32`) |
| `NEXO_SITE_URL` | address of the local frontend (e.g. `http://localhost:5173`) |
| `NEXO_SMTP_HOST` / `NEXO_SMTP_PORTA` | `localhost` / `1025` (`mailpit` / `1025` if the backend runs in a container on the same network) |
| `NEXO_SMTP_AUTENTICAR` / `NEXO_SMTP_STARTTLS` | `false` / `false` |

The frontend needs `NEXO_CONTAS=true`, `NEXO_SITE_URL` (its own address, for the forms' origin
check) and `NEXO_INTERNO_SENHA` equal to the backend's. Legal requirements for accounts: `docs/conformidade-legal.md`.

To see the news of a followed item locally: follow it on the site and open the following page; only facts of the
last 30 days show up.
