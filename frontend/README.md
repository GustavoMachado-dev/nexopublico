# NexoPúblico — frontend

![React Router](https://img.shields.io/badge/React_Router-8-CA4245?logo=reactrouter&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-5-3178C6?logo=typescript&logoColor=white)
![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-4-06B6D4?logo=tailwindcss&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

The website of **NexoPúblico**, a civic-tech platform that turns the Brazilian Chamber of Deputies' open data into
explainable metrics. Server-rendered with React Router 8; it talks only to the project's own API
([`backend/`](../backend)) — no page fetches Chamber data directly.

**Live site:** https://nexopublico.app.br

The interface is in Portuguese (it serves Brazilian citizens). The developer guide, with every convention in detail, is
in [`README.pt-BR.md`](README.pt-BR.md).

## Engineering highlights

- **SSR with progressive enhancement.** Filters are GET forms and account flows are `<Form method="post">`: the
  site works without JavaScript, and JS makes it faster.
- **BFF security model.** The session token lives in an `HttpOnly`, `Secure`, `__Host-` cookie and only the site's
  server sends it to the backend. Every account action checks the request `Origin`; pages with a session are
  `Cache-Control: private, no-store`. No third-party trackers; fonts are self-hosted.
- **Installable PWA.** Web app manifest, a service worker with an offline fallback, a maskable icon, and an app-like
  bottom navigation that appears only when installed (`display-mode: standalone`).
- **Accessibility.** Semantic HTML, skip link, `aria-*` attributes, sortable tables with `aria-sort`, and tables that
  turn into cards on small screens.
- **Performance.** A bounded server-side cache shared across visitors, a client-loader cache (memory +
  `sessionStorage`), intent-based prefetch, and memoized interactive charts (the scatter map updates one SVG node on
  hover instead of ~500).
- **Data UX.** Dark mode, adjustable text size, dense tables with CSV export, and a "how to cite" block with the
  exact Chamber datasets behind each page.
- **Tested.** 243 Vitest tests (December 2026); CI runs typecheck, lint, format check, tests and build on every push
  and pull request to `main` that touches `frontend/`.

## Tech stack

React Router 8 (framework mode, SSR) · React 19 · TypeScript · Tailwind CSS 4 · Vite · Vitest · ESLint · Prettier.

## Getting started

**Prerequisites:** Node.js 24 (the version in the `Dockerfile`) and the backend running on http://localhost:8080.

```sh
npm ci
npm run dev
```

On Windows, `dev.ps1` starts the dev server with user accounts enabled (pair it with the backend's `dev.ps1`).

| Command                                   | Purpose                                              |
| ----------------------------------------- | ---------------------------------------------------- |
| `npm run dev`                             | Development server                                   |
| `npm run build` / `npm start`             | Production build and server                          |
| `npm run typecheck`                       | Route types + `tsc`                                  |
| `npm run lint`                            | ESLint (correctness, layer imports, NexoDoc)         |
| `npm run format:check` / `npm run format` | Prettier                                             |
| `npm test`                                | Unit tests in `test/`, which mirrors `app/` (Vitest) |

## Project structure

```
app/
├── routes/        pages (component + loader); nested routes are folders with a layout.tsx;
│                  routes/embed/ holds the charts other sites can embed
├── resources/     resource routes: robots.txt, sitemap, preview images, Atom feeds, visit beacon, account export
├── redirects/     old addresses that moved: a 301 redirect, no page
├── components/    UI components by domain
├── core/          contracts (ports/) and pure primitives (concurrency/); imports nothing outside core/
├── infra/         adapters: backend HTTP gateway, structured logger, request context, telemetry, production HTTP
│                  server, composition root
├── lib/           functions and hooks; *.server.ts runs only on the server
├── server/        use cases by domain; they reach the API only through the BackendGateway contract
└── types/         API response types
public/            static assets, PWA manifest, service worker, offline page
```

## Configuration

Every environment variable is read, with its default, in [`app/lib/config.server.ts`](app/lib/config.server.ts); the
table with all of them is in [`README.pt-BR.md`](README.pt-BR.md#variáveis-de-ambiente). Production values come from
`backend/implantacao/compose.yaml` and its `.env.exemplo`.

## Deployment

Built from the `Dockerfile`: Node 24 on Alpine, production dependencies only, started with `node` directly as the
unprivileged `node` user. `node --import` loads the OpenTelemetry SDK (`app/infra/telemetry/`) before the server; it
exports traces and metrics over OTLP only when `OTEL_EXPORTER_OTLP_ENDPOINT` is set. The server is our own
(`app/infra/server/`, Express with `@react-router/express`) instead of `react-router-serve`, whose access log wrote
every URL with its query string: it logs one JSON record per request with the path only (no query, IP, User-Agent or
headers), leaves compression to Caddy and closes on the SIGTERM of `docker stop`. The production Compose file, the
Caddyfile and the update script live in [`backend/implantacao/`](../backend/implantacao).

## License

[MIT](../LICENSE) © 2026 Gustavo Machado
