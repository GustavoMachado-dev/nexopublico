/**
 * Composition root: the only module that knows the concrete adapters. The rest of the application depends on the
 * ports in core/ports and imports these instances, already built and typed by their port.
 *
 * Each instance is a process singleton (core/singleton): one logger and one gateway — therefore one shared cache and
 * one set of bulkhead semaphores — per Node process, even when Vite re-evaluates modules in development. Tests replace
 * them with vi.mock("~/infra/container.server").
 *
 * @module ~/infra/container.server
 * @layer infra
 */
import type { BackendGateway } from "~/core/ports/backend";
import type { Logger } from "~/core/ports/logger";
import { singleton } from "~/core/singleton";
import { config } from "~/lib/config.server";
import { HttpBackend } from "./backend/http-backend.server";
import { visitorIp } from "./http/visitor.server";
import { createLogger } from "./log/logger.server";
import { currentRequestId } from "./request-context.server";
import { traceFields } from "./telemetry/trace-context.server";

/**
 * The application logger (process singleton). Every record of a request carries its request_id and, with telemetry
 * on, the trace_id and span_id that link it to the trace.
 *
 * @env NEXO_LOG_NIVEL
 * @env NEXO_LOG_FORMATO
 */
export const logger: Logger = singleton("logger", () =>
  createLogger({
    level: config.log.level,
    format: config.log.format,
    context: () => {
      const requestId = currentRequestId();
      return { ...(requestId ? { request_id: requestId } : {}), ...traceFields() };
    },
  }),
);

/**
 * The backend gateway (process singleton): one shared cache and one set of bulkhead semaphores per process.
 *
 * @env NEXO_API_URL
 * @env NEXO_API_CONCORRENCIA
 * @env NEXO_API_ESPERA_MS
 * @env NEXO_API_TIMEOUT_MS
 */
export const backend: BackendGateway = singleton(
  "backend",
  () =>
    new HttpBackend({
      baseUrl: config.backend.url,
      timeoutMs: config.backend.timeoutMs,
      concurrency: config.backend.concurrency,
      waitMs: config.backend.waitMs,
      internal: config.internal,
      admin: config.panel?.admin ?? null,
      logger: logger.child("backend"),
      visitorIp,
      requestId: currentRequestId,
    }),
);

// Configuration that works but loses features: reported once per process, at startup.
singleton("configuration-warnings", () => {
  const log = logger.child("config");
  // In development, accounts are off unless dev.ps1 (or NEXO_CONTAS=true) started the server: say so, because the
  // only symptom is the account screens missing.
  if (process.env.NODE_ENV === "development" && !config.accounts) {
    log.info("config.accounts_disabled", { effect: "no sign-in, sign-up or Follow", fix: "start with .\\dev.ps1 (NEXO_CONTAS=true)" });
  }
  if (process.env.NODE_ENV !== "production") return true;
  if (!config.siteUrl) log.warn("config.site_url_missing", { effect: "no canonical address, share preview or sitemap" });
  if (config.internal && !config.ipHeader) log.warn("config.ip_header_missing", { effect: "visitor IPs unknown; no per-visitor API limit" });
  return true;
});
