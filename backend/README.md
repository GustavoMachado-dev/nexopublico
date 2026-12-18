# NexoPúblico — backend

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

**NexoPúblico** is a civic-tech platform that turns the Brazilian Chamber of Deputies' open data into
explainable metrics — expenses, roll-call votes, bills, parliamentary fronts and statistical analyses — with the
source of every number. This repository is the API and data pipeline; the website lives in
[`frontend/`](../frontend).

**Live site:** https://nexopublico.app.br · API docs: https://nexopublico.app.br/swagger-ui.html

Code and docs are in English; the interface and the deployment guide are in Portuguese, since the product serves
Brazilian citizens (see [Language](#language)).

## Engineering highlights

- **Hexagonal architecture (Ports & Adapters).** Domain rules in `core`, use cases in `application`, adapters in
  `infrastructure` / `repository`, HTTP in `presentation`. Dependencies point inward.
- **Anti-corruption layer.** The Chamber's API speaks Portuguese and its own model; raw DTOs stay isolated in
  `infrastructure/chamber` and are mapped into the internal domain at the boundary.
- **Security-first.** Argon2id password hashing; HMAC-SHA256 verification codes with constant-time comparison;
  stateless Spring Security; token-bucket rate limiting; a BFF pattern where the session token never reaches the
  browser; least-privilege database roles (the app role cannot run DDL); admin/internal routes never exposed at the edge.
- **A real data pipeline.** Hundreds of thousands of expense rows per year, a year-partitioned table, bulk loads with
  PostgreSQL `COPY`, and Flyway migrations.
- **Performance under load.** Bounded Caffeine caches, `@Cacheable(sync = true)` to collapse concurrent identical work,
  a semaphore that protects the connection pool from CPU-heavy analyses, cache warm-up on boot, and DB reads split
  from CPU computation so connections are released early. See [`docs/desempenho.md`](docs/desempenho.md).
- **Well tested.** About 70 test classes — unit tests plus integration tests against an embedded PostgreSQL, including
  security and concurrency scenarios.
- **Standard APIs.** REST + OpenAPI (Swagger UI), errors as RFC 9457 Problem Details, per-route `Cache-Control`.

## Architecture

```mermaid
flowchart LR
    V[Visitor] --> CF[Cloudflare] --> C[Caddy]
    C -->|pages| FE[Frontend SSR<br/>React Router]
    C -->|/api| BE[Backend<br/>Spring Boot]
    FE -->|BFF: /api + /interno| BE
    BE --> PG[(PostgreSQL 18)]
    BE -->|scheduled loads| CAM[Chamber of Deputies<br/>Open Data API]
```

```mermaid
flowchart TB
    P[presentation<br/>controllers, filters, mappers] --> A[application<br/>services, use cases]
    A --> CO[core<br/>domain model, rules, ports]
    I[infrastructure<br/>Chamber client, security, cache] --> CO
    R[repository<br/>JDBC/JPA adapters] --> CO
```

## Tech stack

Java 21 · Spring Boot 4.1 (Web, Security, Data JPA, Cache, Actuator) · PostgreSQL 18 · Flyway · Caffeine ·
Maven · JUnit 5 + embedded PostgreSQL · Docker / Docker Compose · Caddy · Cloudflare.

## Getting started

**Prerequisites:** JDK 21+ and Docker with its daemon running (Docker Desktop using Linux containers on Windows).

```sh
./mvnw spring-boot:run
```

`spring-boot-docker-compose` starts PostgreSQL and Mailpit (a local SMTP inbox at http://localhost:18025) from
`compose.yaml`. The API listens on http://localhost:8080 and the Swagger UI is at
http://localhost:8080/swagger-ui.html. On Windows, run `./dev.ps1` to start the backend with user accounts enabled.
The script starts Docker Desktop when needed and waits up to 120 seconds for the daemon before running Maven.

If startup fails with `dockerDesktopLinuxEngine` / "The system cannot find the file specified", the Docker
client is installed but cannot reach the daemon. Start Docker Desktop and wait until `docker info` succeeds,
then retry. Running directly from an IDE or with `spring-boot:run` requires Docker to be ready beforehand.
Disabling `spring.docker.compose.enabled` requires a separately running PostgreSQL configured through
`NEXO_DB_URL`, `NEXO_DB_USER` and `NEXO_DB_PASSWORD`.

```sh
./mvnw test             # unit + integration tests (embedded PostgreSQL, no Docker needed)
./mvnw spotless:check   # code hygiene gate used in CI
```

Data is loaded through the admin endpoints (`/admin/cargas/*`) — see [`docs/cargas.md`](docs/cargas.md).

## Project structure

```
src/main/java/br/dev/gfmachado/nexopublico/
├── core/            domain model, rules (statistics, security policies) and ports
├── application/     services and use cases
├── infrastructure/  Chamber API client, security, cache, accounts
├── repository/      persistence adapters
└── presentation/    REST controllers, filters, request/response mapping, schedulers
src/main/resources/db/migration/   Flyway migrations (V1…V18)
implantacao/                       production Compose, Caddyfile and deployment guide
docs/                              architecture, specs, performance and data-loading notes
```

## Deployment

Single VPS with Docker Compose behind Cloudflare; only Caddy has a public port. The full guide, in Portuguese, is in
[`implantacao/README.md`](implantacao/README.md); `implantacao/atualizar.sh` updates the server.

## Documentation

| Document | Topic |
|---|---|
| [`docs/arquitetura.md`](docs/arquitetura.md) | Architecture and layering |
| [`docs/desempenho.md`](docs/desempenho.md) | Performance analysis and the optimizations applied |
| [`docs/cargas.md`](docs/cargas.md) | Data loading from the Chamber |
| [`docs/conformidade-legal.md`](docs/conformidade-legal.md) | LGPD (Brazilian data-protection law) compliance |
| [`docs/camara-api-er.md`](docs/camara-api-er.md) | How the Chamber API organizes its data |
| [`docs/relatorio-api-camara-modelagem.pdf`](docs/relatorio-api-camara-modelagem.pdf) | Research on the Chamber API and the proposed data model |
| [`docs/spec-circulacao.md`](docs/spec-circulacao.md) | Previews, citation, sitemap, downloadable datasets, embeddable charts and feeds |
| [`docs/spec-contas-ia-infra.md`](docs/spec-contas-ia-infra.md) | Accounts, followed items, personal API keys and the infrastructure shape |

## Language

Identifiers and comments are in English. The Chamber's Portuguese vocabulary stays confined to the external DTOs in
`infrastructure/chamber`, behind the anti-corruption layer; [`docs/GLOSSARY.md`](docs/GLOSSARY.md) maps the
Portuguese domain terms to the English names. User-facing text and the deployment guide (`implantacao/`) stay in
Portuguese.

## License

[MIT](LICENSE) © 2026 Gustavo Machado
