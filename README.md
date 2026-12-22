# NexoPúblico

![CI backend](https://github.com/GustavoMachado-dev/nexopublico/actions/workflows/backend.yml/badge.svg)
![CI frontend](https://github.com/GustavoMachado-dev/nexopublico/actions/workflows/frontend.yml/badge.svg)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

**NexoPúblico** is a civic-tech platform that turns the Brazilian Chamber of Deputies' open data into explainable
metrics: expenses, roll-call votes, bills, parliamentary fronts and statistical analyses, each number with its
source.

**Live site:** https://nexopublico.app.br · **API docs:** https://nexopublico.app.br/swagger-ui.html

The interface is in Portuguese because the product serves Brazilian citizens. Code, comments and technical
documentation are in English.

## Repository layout

| Folder | What it is |
|---|---|
| [`backend/`](backend) | API and data pipeline: Java 21, Spring Boot 4.1, PostgreSQL 18, hexagonal architecture |
| [`frontend/`](frontend) | Website: React Router 8 with SSR, React 19, TypeScript, Tailwind CSS 4, installable PWA |
| [`backend/implantacao/`](backend/implantacao) | Production setup: Docker Compose, Caddy, Cloudflare-only firewall, update script |

```mermaid
flowchart LR
    V[Visitor] --> CF[Cloudflare] --> C[Caddy]
    C -->|pages| FE[frontend<br/>SSR + BFF]
    C -->|/api| BE[backend<br/>Spring Boot]
    FE -->|/api, /interno, /admin| BE
    BE --> PG[(PostgreSQL 18)]
    BE -->|scheduled loads| CAM[Chamber of Deputies<br/>Open Data]
```

## Highlights

- **Hexagonal backend** with an anti-corruption layer over the Chamber's API, bulk loads with PostgreSQL `COPY`,
  a year-partitioned expenses table and automatic repair of missing terms and years.
- **Server-rendered frontend** that works without JavaScript, a BFF whose session token lives in an `HttpOnly`
  cookie that page scripts cannot read (only the site's server sends it to the API), and an installable PWA.
- **Security in layers:** Argon2id, HMAC verification codes, same-origin checks, rate limits, least-privilege
  database roles, admin routes never exposed at the edge, an origin that accepts only Cloudflare with
  Authenticated Origin Pulls.
- **Tested:** 412 backend tests (unit and integration against an embedded PostgreSQL) and 285 frontend tests
  (Vitest), counted in December 2026. CI runs them on every push and pull request to `main` that touches the
  folder.

Each folder has its own README with the details: [backend](backend/README.md) · [frontend](frontend/README.md).

## Running locally

Requirements: JDK 21, Node 24 and Docker (for PostgreSQL).

```bash
# backend: API on http://localhost:8080
cd backend
./mvnw spring-boot:run

# frontend: site on http://localhost:5173, talking to the local API
cd frontend
npm ci
npm run dev
```

The backend README explains the database setup and the first data load; the production guide is
[`backend/implantacao/README.md`](backend/implantacao/README.md) (in Portuguese).

## Origin and acknowledgments

NexoPúblico began as a class assignment. In the second semester of 2025, in the course Data Collection,
Preparation and Analysis (Coleta, Preparação e Análise de Dados) taught by Prof. Lucas R. C. Pessuto at PUCRS,
Gustavo Machado, Vicente Piltcher and Murilo Scheffel built a Health Engagement Index from the Chamber's open data
and crossed it with the parliamentary allowance expenses
([CPAD-TF-EXTENSIONISTA](https://github.com/GustavoMachado-dev/CPAD-TF-EXTENSIONISTA)). A few weeks after the
presentation, Gustavo started the first drafts and took NexoPúblico on as a project to continue independently, to
apply what was learned in the course and also in full-stack development. The code began to take shape in October 2026.

Thanks to Prof. Lucas Pessuto for the assignment that started it all, and for the lesson behind every metric on the
site: an indicator is only worth something when you can explain how it was built. Thanks also to Vicente and Murilo
for the partnership in the class project.

## License

[MIT](LICENSE). The data comes from the Chamber of Deputies' open data portal
(https://dadosabertos.camara.leg.br).
