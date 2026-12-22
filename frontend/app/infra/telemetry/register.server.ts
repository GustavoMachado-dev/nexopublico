/**
 * Entry of `node --import` (Dockerfile CMD): starts the OpenTelemetry SDK before react-router-serve imports express
 * and node:http, the only order in which the HTTP instrumentation can patch the server. Without
 * OTEL_EXPORTER_OTLP_ENDPOINT it returns at once: the SDK is not even loaded.
 *
 * The SDK is flushed on SIGTERM and SIGINT, next to react-router-serve's own handlers that close the server.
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
