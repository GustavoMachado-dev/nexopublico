# NexoPúblico — backend

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

The API and data pipeline of **NexoPúblico** (overview in the [root README](../README.md)). The website lives in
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
  stateless Spring Security; token-bucket rate limiting; least-privilege database roles (the app role cannot run
  DDL); `/admin`, `/interno` and `/actuator` are never exposed at the edge. Account calls come only from the
  site's server (BFF), which keeps the session token in an `HttpOnly` cookie.
- **A real data pipeline.** Hundreds of thousands of expense rows per year, a year-partitioned table, bulk loads with
  PostgreSQL `COPY`, Flyway migrations and scheduled repair of missing terms and years.
- **Performance under load.** Bounded Caffeine caches, `@Cacheable(sync = true)` to collapse concurrent identical work,
  a semaphore that keeps CPU-heavy analyses from holding pool connections while they wait, cache warm-up on boot, and
  DB reads split from CPU computation so connections are released early. See [`docs/desempenho.md`](docs/desempenho.md).
- **Tested.** 395 tests in 74 test classes (December 2026): unit tests plus integration tests against an embedded
  PostgreSQL, including security and concurrency scenarios.
- **Standard APIs.** REST + OpenAPI (Swagger UI), errors as RFC 9457 Problem Details, `Cache-Control` per route.

## Architecture

```mermaid
flowchart TB
    P[presentation<br/>controllers, filters, mappers, schedulers] --> A[application<br/>services, use cases]
    A --> CO[core<br/>domain model, rules, ports]
    I[infrastructure<br/>Chamber client, security, cache, mail] --> CO
    R[repository<br/>JDBC/JPA adapters] --> CO
```

The deployment view (Cloudflare, Caddy, frontend, backend, PostgreSQL) is in the [root README](../README.md); the
layers are detailed in [`docs/arquitetura.md`](docs/arquitetura.md).

## Tech stack

Java 21 · Spring Boot 4.1 (Web MVC, Security, Data JPA, Validation, Cache, Mail, Actuator) · PostgreSQL 18 · Flyway ·
Caffeine · springdoc-openapi · Maven · JUnit 6 + embedded PostgreSQL · Docker Compose · Caddy · Cloudflare.

## Getting started

**Prerequisites:** JDK 21 and Docker with its daemon running (Docker Desktop with Linux containers on Windows).

```sh
./mvnw spring-boot:run
```

`spring-boot-docker-compose` starts PostgreSQL and Mailpit (a local SMTP inbox at http://localhost:18025) from
`compose.yaml`. The API listens on http://localhost:8080 and the Swagger UI is at
http://localhost:8080/swagger-ui.html. On Windows, `./dev.ps1` starts the backend with user accounts enabled; it
starts Docker Desktop when needed and waits up to 120 seconds for the daemon.

If startup fails with `dockerDesktopLinuxEngine` / "The system cannot find the file specified", the Docker client
cannot reach the daemon: start Docker Desktop, wait until `docker info` succeeds and retry. To use a PostgreSQL you
run yourself, set `SPRING_DOCKER_COMPOSE_ENABLED=false` and `NEXO_DB_URL`, `NEXO_DB_USER`, `NEXO_DB_PASSWORD`.

```sh
./mvnw verify                                   # full test suite, as in CI (embedded PostgreSQL, no Docker)
./mvnw spotless:check                           # formatting gate used in CI
./mvnw test -Dgroups=camara -DexcludedGroups=   # tests that call the real Chamber API (need internet)
```

Data is loaded through the admin endpoints (`/admin/cargas/*`); see [`docs/cargas.md`](docs/cargas.md).

## Project structure

```
src/main/java/br/dev/gfmachado/nexopublico/
├── core/            domain model, rules (statistics, security policies) and ports
├── application/     services and use cases
├── infrastructure/  Chamber API client, security, cache, accounts and mail, dataset export storage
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
| [`docs/GLOSSARY.md`](docs/GLOSSARY.md) | Portuguese domain terms and their English names in the code |

## Language

Identifiers and comments are in English. The Chamber's Portuguese vocabulary stays in the raw DTOs of
`infrastructure/chamber`, behind the anti-corruption layer. Public contracts keep their Portuguese names through
explicit mappings: URLs, query parameters, JSON keys, database names and environment variables. User-facing text and
the deployment guide (`implantacao/`) stay in Portuguese.

## License

[MIT](../LICENSE) © 2026 Gustavo Machado
