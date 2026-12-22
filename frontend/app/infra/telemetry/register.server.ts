/**
 * Entry of `node --import` (Dockerfile CMD): starts the OpenTelemetry SDK before the site server
 * (infra/server/start.server) imports express and node:http, the only order in which the HTTP instrumentation can
 * patch the server. Without OTEL_EXPORTER_OTLP_ENDPOINT it returns at once: the SDK is not even loaded.
 *
 * The SDK is flushed on SIGTERM and SIGINT, next to the site server's own handlers that close it
 * (infra/server/site-server.server).
 *
 * @module ~/infra/telemetry/register.server
 * @layer infra
 */
import { telemetryEnabled } from "./environment.server.ts";

if (telemetryEnabled(process.env)) {
  const { startTelemetry } = await import("./sdk.server.ts");
  const telemetry = startTelemetry(process.env);
  for (const signal of ["SIGTERM", "SIGINT"] as const) process.once(signal, () => void telemetry?.shutdown());
}
