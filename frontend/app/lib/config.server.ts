/**
 * Frontend configuration from environment variables (read only on the server). This module only reads and
 * normalizes; the warnings about incomplete configuration are logged by the composition root
 * (infra/container.server), which owns the logger.
 *
 * @module ~/lib/config.server
 * @layer infra
 */
import type { LogLevel } from "~/core/ports/logger";

const LOG_LEVELS: readonly LogLevel[] = ["debug", "info", "warn", "error"];

function positive(value: string | undefined, fallback: number): number {
  const n = Number(value);
  return Number.isFinite(n) && n > 0 ? n : fallback;
}

/** Shortest panel password accepted; `openssl rand -hex 32` gives 64 characters. */
export const PANEL_PASSWORD_MIN_LENGTH = 20;

/**
 * The panel password, checked once at startup: /painel triggers data loads from the public internet, so a password
 * shorter than PANEL_PASSWORD_MIN_LENGTH stops the server instead of running with one that falls to guessing.
 *
 * @throws An Error at startup when NEXO_PAINEL_SENHA is set and too short.
 */
export function panelPassword(value: string | undefined): string | undefined {
  if (value && value.length < PANEL_PASSWORD_MIN_LENGTH) {
    throw new Error(`NEXO_PAINEL_SENHA tem ${value.length} caracteres; o mínimo é ${PANEL_PASSWORD_MIN_LENGTH} (gere com: openssl rand -hex 32)`);
  }
  return value;
}

const panelSecret = panelPassword(process.env.NEXO_PAINEL_SENHA);

/**
 * The frontend's configuration, read once from the environment at startup.
 *
 * @env NEXO_SITE_URL
 * @env NEXO_API_URL
 * @env NEXO_INTERNO_SENHA
 * @env NEXO_CABECALHO_IP
 * @env NEXO_LIMITE_PAGINAS_POR_MINUTO
 * @env NEXO_LIMITE_PAGINAS_RAJADA
 * @env NEXO_CONTAS
 * @env NEXO_PAINEL_SENHA
 * @env NEXO_TURNSTILE_CHAVE
 * @env NEXO_TURNSTILE_SEGREDO
 * @env NEXO_CACHE_BORDA
 */
export const config = {
  /** Application log (infra/log): minimum level and format. JSON lines in production, readable text otherwise. */
  log: {
    level: (LOG_LEVELS as readonly string[]).includes(process.env.NEXO_LOG_NIVEL ?? "") ? (process.env.NEXO_LOG_NIVEL as LogLevel) : "info",
    format: (process.env.NEXO_LOG_FORMATO ?? (process.env.NODE_ENV === "production" ? "json" : "texto")) === "json" ? "json" : "text",
  } as { level: LogLevel; format: "json" | "text" },
  /**
   * Backend address and the limits of the calls this server makes to it (infra/backend). `concurrency` is the
   * bulkhead for the visitors' calls: above it, calls wait up to `waitMs` for a free slot and then answer 503.
   *
   * @remarks The default, 16, is about 1.6× the backend's connection pool (10). Measured with real data
   * (docs/relatorios/09): above the pool size, extra calls only queue inside the backend, where the API's other
   * consumers wait behind them.
   */
  backend: {
    url: (process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, ""),
    timeoutMs: positive(process.env.NEXO_API_TIMEOUT_MS, 20_000),
    concurrency: Math.floor(positive(process.env.NEXO_API_CONCORRENCIA, 16)),
    waitMs: positive(process.env.NEXO_API_ESPERA_MS, 10_000),
  },
  /**
   * Public address of the site (e.g. https://nexopublico.app.br), for absolute links: canonical,
   * share previews, sitemap, feeds and citations. Never inferred from the Host header, which comes from the
   * client. Without it, those parts are left out.
   */
  siteUrl: (process.env.NEXO_SITE_URL ?? "").replace(/\/$/, "") || null,
  /** Public address of the API, for the Swagger and OpenAPI links. */
  publicApi: (process.env.NEXO_API_PUBLICA_URL ?? process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, ""),
  /** Project repository (the link disappears if it is not set). */
  repository: process.env.NEXO_REPOSITORIO_URL || null,
  /** Credential for the API's /interno endpoints (visit recording). Without a password, visits are not counted. */
  internal: process.env.NEXO_INTERNO_SENHA
    ? { user: process.env.NEXO_INTERNO_USUARIO || "frontend", password: process.env.NEXO_INTERNO_SENHA }
    : null,
  /**
   * Header in which the reverse proxy reports the visitor's IP (e.g. X-Real-IP). Used for the per-visitor
   * request limit and for visit counting. Without it, the visitor's IP is unknown.
   */
  ipHeader: process.env.NEXO_CABECALHO_IP || null,
  /**
   * Per-visitor page limit (lib/rate-limit.server.ts): pages refilled per minute and the burst a visitor may use at
   * once. An invalid or non-positive value falls back to the default, so a typo cannot reject every request.
   */
  pageLimit: {
    perMinute: positive(process.env.NEXO_LIMITE_PAGINAS_POR_MINUTO, 60),
    burst: positive(process.env.NEXO_LIMITE_PAGINAS_RAJADA, 30),
  },
  /** User accounts (docs/spec-contas-ia-infra.md). When disabled, the account pages respond 404. */
  accounts: process.env.NEXO_CONTAS === "true",
  /**
   * Isolated admin panel (/painel), where the admin triggers and follows data loads. Requires two things and is
   * enabled only with both: NEXO_PAINEL_SENHA (logs into /painel) and the backend's /admin credential
   * (NEXO_ADMIN_SENHA — the same value as the backend's NEXO_ADMIN_PASSWORD), with which the site's server calls
   * /admin/cargas over the internal network. Without them, the /painel pages respond 404.
   */
  panel:
    panelSecret && (process.env.NEXO_ADMIN_SENHA || process.env.NEXO_ADMIN_PASSWORD)
      ? {
          password: panelSecret,
          admin: {
            user: process.env.NEXO_ADMIN_USUARIO || process.env.NEXO_ADMIN_USER || "admin",
            password: (process.env.NEXO_ADMIN_SENHA || process.env.NEXO_ADMIN_PASSWORD) as string,
          },
        }
      : null,
  /**
   * Cloudflare Turnstile on sign-up and password recovery, the forms that send e-mails to any address: a bot cannot
   * use up the daily e-mail cap (security report 20, M2). Enabled only with both keys; without them, nothing changes.
   */
  turnstile:
    process.env.NEXO_TURNSTILE_CHAVE && process.env.NEXO_TURNSTILE_SEGREDO
      ? { siteKey: process.env.NEXO_TURNSTILE_CHAVE, secret: process.env.NEXO_TURNSTILE_SEGREDO }
      : null,
  /**
   * Edge cache (Cloudflare): how many seconds the CDN may keep a public page (`s-maxage`, lib/edge-cache.server.ts);
   * the backend purges the CDN at the end of each data load (NEXO_CLOUDFLARE_*). 0, the default, turns it off: pages
   * go out without Cache-Control, as before. When on, the browser reports the page views (components/visit-beacon),
   * since a page served from the edge never reaches this server.
   */
  edgeCacheSeconds: Math.floor(positive(process.env.NEXO_CACHE_BORDA, 0)),
  /** Contact channel for data subjects (LGPD), in the Privacy Policy. */
  privacyEmail: process.env.NEXO_EMAIL_PRIVACIDADE || "privacidade@nexopublico.app.br",
};
