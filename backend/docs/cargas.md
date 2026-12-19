# Data loading

How the Chamber's data gets into the database, automatically and by hand. The architecture behind it is in
[`arquitetura.md`](arquitetura.md); the production steps are in
[`../implantacao/README.md`](../implantacao/README.md), section 6.

## How it works

- **The database is the source, not a cache.** The Chamber API and file portal only feed the database. A visitor's
  request never calls the Chamber; it reads what has already been loaded.
- **Two families of data loads.** **Reference data** (`cadastros`) of a legislative term: terms, parties (of the term
  and the two before it), deputies and their history, legislative bodies and membership, parliamentary fronts and
  members. **Years**: the year's legislative proposals, events, voting events and expenses, then the summaries
  (attendance, party loyalty, government alignment, legislative output). The years depend on the reference data.
- **Idempotent by hash.** Each downloaded file is compared by SHA-256 with the last completed load of the same file.
  When it has not changed, the step returns `SEM_MUDANCAS` without opening a load or rewriting anything. `forcar=true`
  reloads anyway (for example, after changing an import script).
- **Validated and atomic.** A bulk file is copied into a staging area (`COPY`) and imported by its SQL script in one
  transaction, with format and sanity checks against the last completed load; the expense file is streamed and
  replaces the year's rows. A file that fails validation is `RECUSADA` and the database is unchanged. A sequence of steps stops at the first failure, because later steps depend on earlier
  ones.
- **One data load at a time.** An instance-level lock (`SynchronizationService`) serializes the loads. A manual call
  that finds a load running gets **409** at once; the scheduled jobs wait for it (see below). The calls are
  **synchronous**: they respond when the load ends.
- **After a load that wrote data**, the backend clears its read caches, purges the Cloudflare cache when configured,
  and regenerates the year's downloadable dataset files. A load that changed nothing leaves them alone.
- **Recorded.** Each import of a file or API resource is recorded in `controle.carga` with its outcome (completed,
  rejected or failed); see `GET /admin/cargas`.

## Automatic loads

Enabled with `NEXO_AGENDAMENTO=true` (off by default, so development never downloads data; the production Compose
file turns it on). Times are Brasília time.

| Job | When | What |
|---|---|---|
| `DataRepair` | 60 s after startup, then every 2 min | Loads **one** missing item per round: first the reference data of each legislative term since the one in progress in 2008, then each year from 2008 to the current one, newest first (in January the current year is left to the daily job). A new server or a lost volume rebuilds itself. An item that keeps failing waits 1 h, then twice as long after each failure, up to 24 h; the 4th attempt logs an error. |
| `DataLoadScheduler`, daily | 05:30 | The current year (in January, also the previous one, which still receives December data). Unchanged files are skipped. |
| `DataLoadScheduler`, weekly | Sunday 04:00 | Reference data of the current legislative term. |
| `DatasetExportRepair` | 30 s after startup, then every 6 h | Regenerates downloadable dataset files that are recorded but missing from disk. On by default (`nexopublico.exportacao.reparo`), independent of `NEXO_AGENDAMENTO`. |

A scheduled job that finds another load running waits up to 3 hours for the lock (a repair can hold it that long);
the repair simply tries again in its next round.

## Manual loads: enabling `/admin`

The data load endpoints live under `/admin`, protected by HTTP Basic. Without a password, no user is created and
`/admin` is unreachable.

| Variable | Role | Default |
|---|---|---|
| `NEXO_ADMIN_USER` | Basic user | `admin` |
| `NEXO_ADMIN_PASSWORD` | Basic password; empty disables `/admin` | empty |

In production the password goes in `.env`. Caddy answers 404 for `/admin`; the backend port listens only on the
server's loopback, so manual loads go through an SSH tunnel:

```sh
ssh -N -L 8080:localhost:8080 nexo@<server>      # leave it running, then call localhost:8080 as below
```

## The `carga` scripts

[`../implantacao/carga.sh`](../implantacao/carga.sh) (Bash) and [`carga.ps1`](../implantacao/carga.ps1)
(PowerShell) read the credential and the base URL from the environment (`NEXO_ADMIN_USER`, `NEXO_ADMIN_PASSWORD`,
`NEXO_API_URL`, default `http://localhost:8080`) and print one line per step.

| Action | Bash | PowerShell |
|---|---|---|
| Recent loads | `./carga.sh status` | `.\carga.ps1 status` |
| Reference data of a term | `./carga.sh cadastros 57` | `.\carga.ps1 cadastros 57` |
| A whole year | `./carga.sh ano 2025` | `.\carga.ps1 ano 2025` |
| Reload unchanged files | `./carga.sh ano 2025 --forcar` | `.\carga.ps1 ano 2025 -Forcar` |
| Only the expenses | `./carga.sh despesas 2025` | `.\carga.ps1 despesas 2025` |
| Recalculate summaries | `./carga.sh resumos 2025` | `.\carga.ps1 resumos 2025` |
| Regenerate the downloadable dataset | `./carga.sh exportacoes 2025` | `.\carga.ps1 exportacoes 2025` |

```sh
read -rs NEXO_ADMIN_PASSWORD && export NEXO_ADMIN_PASSWORD   # without leaving it in the shell history
./carga.sh cadastros 57
./carga.sh ano 2025
```

## Endpoints

All under `/admin/cargas`, all with Basic auth. They are left out of the public OpenAPI document;
`presentation/api/AdminDataLoadsApi.java` declares them.

| Method and route | What it does |
|---|---|
| `POST /admin/cargas/cadastros?legislatura=57&forcar=false` | Reference data of a legislative term |
| `POST /admin/cargas/anos/{ano}?forcar=false` | The year's files, expenses and, if anything changed, the summaries |
| `POST /admin/cargas/despesas/{ano}` | Only the year's allowance (CEAP) expenses, skipped if unchanged |
| `POST /admin/cargas/resumos/{ano}` | Recalculates only the year's summaries |
| `POST /admin/cargas/exportacoes/{ano}` | Regenerates the year's downloadable dataset from the database (no download); returns the files |
| `GET /admin/cargas?limite=50` | Recent loads from `controle.carga` (`limite` 1 to 500) |

The admin panel uses a background queue on top of the same lock: tasks run one at a time on a single thread and
report each step as it ends. The queue lives in memory and is lost on a restart; `controle.carga` keeps the
definitive history.

| Method and route | What it does |
|---|---|
| `POST /admin/cargas/fila?tipo={tipo}&valor={n}&forcar=false` | Queues a task and answers **202**. `tipo` (any case): `cadastros` (`valor` = legislative term), or `ano`, `proposicoes`, `eventos`, `votacoes`, `despesas`, `resumos` (`valor` = year). `proposicoes`, `eventos` and `votacoes` load only that group of the year's files, then the summaries if anything changed |
| `GET /admin/cargas/fila` | Running task with its steps, pending tasks and the last 30 finished |
| `DELETE /admin/cargas/fila/{id}` | Cancels a task that is still pending |
| `POST /admin/cargas/fila/limpar-historico` | Clears the finished tasks |

## Reading the result

Each load returns one item per step:

```json
[
  { "cargaId": 412, "recurso": "votacoes", "referencia": 2025, "situacao": "CONCLUIDA",
    "linhasLidas": 13827, "linhasGravadas": 13803, "linhasIgnoradas": 0, "duracaoMs": 1200, "erro": null }
]
```

| `situacao` | Meaning |
|---|---|
| `CONCLUIDA` | Imported |
| `SEM_MUDANCAS` | Same file as the last completed load; nothing was rewritten |
| `INDISPONIVEL` | The Chamber has not published the file yet (e.g. a year without data) |
| `RECUSADA` | Failed format or sanity validation; rolled back, database unchanged; reason in `erro` |
| `FALHOU` | Unexpected error; reason in `erro` |

A difference between `linhasLidas` and `linhasGravadas` is normal: repeated and out-of-scope rows are ignored.

## First load in development

Development runs with the automatic loads off, so load by hand: reference data first, then the years, newest first.
The reference data of the current term and one year are enough for a usable site.

```sh
curl -u admin -X POST 'http://localhost:8080/admin/cargas/cadastros?legislatura=57' -m 600
curl -u admin -X POST  http://localhost:8080/admin/cargas/anos/2025 -m 1800
curl -u admin          http://localhost:8080/admin/cargas
```

`curl -u admin` without the password makes curl prompt for it. In Windows PowerShell, `curl` is an alias of
`Invoke-WebRequest`; use `carga.ps1` instead.

## From the site: `/painel`

The frontend has an isolated admin area at `/painel`, with its own password, where the admin queues loads (also over
a range of years) and follows each step live through the queue above. It is off without `NEXO_PAINEL_SENHA`; see
[`../../frontend/README.pt-BR.md`](../../frontend/README.pt-BR.md#painel-de-administração-painel).

## Where the files live

The files downloaded from the Chamber (`bruto`) and the downloadable dataset (`exportacao`) live outside the database,
so a load can be reprocessed and the dataset served without touching the database.

| Environment | Variables | Default |
|---|---|---|
| Outside Docker (Maven) | `NEXO_DIRETORIO_BRUTO`, `NEXO_DIRETORIO_EXPORTACAO` | `~/nexopublico-dados/bruto`, `~/nexopublico-dados/exportacao` |
| Production Compose | `NEXO_PASTA_BRUTO`, `NEXO_PASTA_EXPORTACAO` (host folders) | Docker volumes |

Deleting these folders does not touch the database: the next load downloads its files again, and
`DatasetExportRepair` regenerates the missing dataset files.
