# Data loading (admin)

Operational guide to how the administrator loads and updates the Chamber's data. The
architecture behind it is in [`arquitetura.md`](arquitetura.md); the production
steps, in [`../implantacao/README.md`](../implantacao/README.md), section 6.

## How it works (the essentials)

- **The database is the source, not a cache.** The Chamber API only **feeds the database**. A
  visitor's search never calls the Chamber — it reads only what has already been loaded.
- **Two families of data loads:** **reference data** (`cadastros`: deputies, parties, legislative bodies,
  parliamentary fronts — valid for the whole legislative term) and **years** (legislative proposals, events,
  voting events and expenses of one year, plus the summaries).
- **Idempotent by hash.** Each downloaded file is compared by **SHA-256** with the last
  data load; if it has not changed, the load is skipped (`SEM_MUDANCAS`) and nothing is rewritten.
- **One data load at a time.** If one is already running, the new one gets **409**
  (`DataLoadInProgressException`). The calls are **synchronous**: they respond when they finish.
- **Everything is recorded** in `controle.carga` (see `GET /admin/cargas`).

## Quick way: the `carga` scripts

In [`../implantacao/`](../implantacao) there are two shortcuts that read the admin credential from the
**environment itself** (`NEXO_ADMIN_USER`, `NEXO_ADMIN_PASSWORD`, `NEXO_API_URL`) and trigger
loads, reviews and updates without building requests by hand:

| Action | PowerShell (Windows/local) | Bash (server) |
|---|---|---|
| Review status | `.\carga.ps1 status` | `./carga.sh status` |
| Load reference data | `.\carga.ps1 cadastros 57` | `./carga.sh cadastros 57` |
| Load a year | `.\carga.ps1 ano 2025` | `./carga.sh ano 2025` |
| Update (force) | `.\carga.ps1 ano 2025 -Forcar` | `./carga.sh ano 2025 --forcar` |
| Recalculate summaries | `.\carga.ps1 resumos 2025` | `./carga.sh resumos 2025` |

```powershell
$env:NEXO_ADMIN_PASSWORD = 'a-local-password'   # the same one the backend was started with
cd nexopublico-backend\implantacao
.\carga.ps1 cadastros 57
.\carga.ps1 ano 2025
.\carga.ps1 status
```

The rest of this guide details the endpoints behind these scripts, for those who prefer to
call them directly or automate.

## From the site: the `/painel` panel

The no-terminal way. The frontend has an isolated area at **`/painel`** (admin only, with its
own password) where you can **queue several data loads** and follow **each step
live**. The loads run one at a time on the server; the site uses the backend's queue
(`/admin/cargas/fila`, below). It is enabled with `NEXO_PAINEL_SENHA` in the frontend; details in
`../../nexopublico-frontend/README.md`.

## 1. Enable `/admin`

The data load endpoints live under `/admin`, protected by **HTTP Basic**. Without a password,
**no user is created and `/admin` is unreachable**. Set the password before starting the
backend:

| Variable | Role | Default |
|---|---|---|
| `NEXO_ADMIN_USER` | Basic user | `admin` |
| `NEXO_ADMIN_PASSWORD` | Basic password; **empty = `/admin` disabled** | — |

```powershell
# local development (PowerShell), before ./mvnw spring-boot:run
$env:NEXO_ADMIN_PASSWORD = 'a-local-password'
.\mvnw spring-boot:run
```

In production, the password goes in `.env` (see deployment). `/admin` is **not** exposed by
Caddy: it can only be reached from the server itself (section 5).

## 2. Endpoints

All under `/admin/cargas`, all require Basic auth. `forcar=true` reloads even if the
file has not changed (ignores the SHA-256).

| Method and route | What it loads |
|---|---|
| `POST /admin/cargas/cadastros?legislatura={n}&forcar=false` | legislative terms, parties, deputies (+history), legislative bodies (+membership), parliamentary fronts (+members) |
| `POST /admin/cargas/anos/{ano}?forcar=false` | the year's legislative proposals, events, voting events and expenses, and the summaries |
| `POST /admin/cargas/despesas/{ano}` | only the year's allowance (CEAP) expenses |
| `POST /admin/cargas/resumos/{ano}` | recalculates only the summaries (attendance, party loyalty, government alignment, legislative output) |
| `POST /admin/cargas/exportacoes/{ano}` | regenerates the year's downloadable dataset (without downloading data) |
| `GET  /admin/cargas?limite=50` | status of recent data loads (from `controle.carga`) |

For the panel, there is a background **queue**: it queues several data loads, which run
**one at a time**, each one reporting its **steps live** (each resource).

| Method and route | What it does |
|---|---|
| `POST /admin/cargas/fila?tipo={cadastros\|ano\|proposicoes\|eventos\|votacoes\|despesas\|resumos}&valor={n}&forcar=false` | queues a data load (**202**); `valor` is the legislative term (`cadastros`) or the year (the others). The `proposicoes`/`eventos`/`votacoes` groups load only that set for the year (and recalculate the summaries) |
| `GET  /admin/cargas/fila` | queue state: running (with steps), pending and finished |
| `DELETE /admin/cargas/fila/{id}` | cancels a task that is still **pending** |
| `POST /admin/cargas/fila/limpar-historico` | clears the history of finished tasks (in memory) |

## 3. First load (empty database)

Mandatory order: **reference data first, then the years** (from the most recent to the
oldest). The legislative terms currently open are **57, 56, 55**.

### PowerShell (Windows, local development)

```powershell
$cred = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes('admin:a-local-password')) }

# 1) Reference data for the current legislative term (fast, ~30 s)
Invoke-RestMethod -Method Post -Headers $cred -TimeoutSec 600 `
  'http://localhost:8080/admin/cargas/cadastros?legislatura=57'

# 2) One year at a time (most recent first). It downloads a lot; give it time.
Invoke-RestMethod -Method Post -Headers $cred -TimeoutSec 1800 `
  'http://localhost:8080/admin/cargas/anos/2025'

# Status of the data loads
Invoke-RestMethod -Headers $cred 'http://localhost:8080/admin/cargas'
```

### curl (Git Bash, Linux, server)

```sh
curl -u admin -X POST 'http://localhost:8080/admin/cargas/cadastros?legislatura=57' -m 600
curl -u admin -X POST  http://localhost:8080/admin/cargas/anos/2025 -m 1800
curl -u admin          http://localhost:8080/admin/cargas
```

> `curl -u admin` (without the password on the command line) makes curl **prompt** for the password, without
> leaving it in the shell history. In PowerShell, `curl` is an alias for `Invoke-WebRequest` and does not accept
> `-u`; use the `Invoke-RestMethod` above.

For a usable site, the **reference data** (fills the lists of deputies, legislative bodies
and parliamentary fronts) and **one year** (fills voting events, proposals and spending) are enough. Load more years
later, one by one.

## 4. Reading the result

Each data load returns a list, one item per resource:

```json
[
  { "recurso": "votacoes",  "referencia": 2025, "situacao": "CONCLUIDA",
    "linhasLidas": 13827, "linhasGravadas": 13803, "linhasIgnoradas": 0,
    "duracaoMs": 1200, "erro": null }
]
```

| Status (`situacao`) | Meaning |
|---|---|
| `CONCLUIDA` | imported successfully |
| `SEM_MUDANCAS` | file identical to the one in the last data load; nothing was rewritten |
| `INDISPONIVEL` | the file does not exist at the Chamber yet (e.g. a year without data) |
| `RECUSADA` | failed validation (format/sanity); the data load was **rolled back** and the database did not change — reason in `erro` |
| `FALHOU` | unexpected error during the data load — reason in `erro` |

A difference between `linhasLidas` and `linhasGravadas` is normal: repeated or out-of-scope
rows are ignored.

## 5. In production (SSH tunnel)

`/admin` only responds to requests from the server itself. From your machine, open a tunnel and
trigger through `localhost`:

```sh
ssh -N -L 8080:localhost:8080 user@server      # leave it running in a terminal
# in another terminal, the same curl commands from section 3
```

## 6. Updates and maintenance

- **Reload a year whose hash has not changed:** add `?forcar=true`.
- **Only the expenses** (without reprocessing voting events/proposals): `POST /admin/cargas/despesas/{ano}`.
- **Recalculate summaries** after a change to a calculation rule: `POST /admin/cargas/resumos/{ano}`.
- **Automatic data loads** (`NEXO_AGENDAMENTO=true`, Brasília time): every day at
  **05:30** the current year; every Sunday at **04:00** the reference data for the current legislative term.
  Disabled by default in development.

## 7. Where the files live

The files downloaded from the Chamber (`bruto`, i.e. raw, ~430 MB per year) and the downloadable dataset
(`exportacao`) live **outside the database**, so they can be reprocessed without downloading again:

| Environment | Variables | Default |
|---|---|---|
| Outside Docker (Maven) | `NEXO_DIRETORIO_BRUTO`, `NEXO_DIRETORIO_EXPORTACAO` | `~/nexopublico-dados/{bruto,exportacao}` |
| Docker / production | `NEXO_PASTA_BRUTO`, `NEXO_PASTA_EXPORTACAO` | Docker volumes |

Deleting these folders does not delete the database; it only forces a new download on the next data load.
