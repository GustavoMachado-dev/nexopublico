/**
 * The switch of the telemetry, apart from the SDK so that register.server.ts can read it without loading the SDK.
 *
 * @module ~/infra/telemetry/environment.server
 * @layer infra
 */

/** Process environment, or the variables a test passes. */
export type Environment = Readonly<Record<string, string | undefined>>;

/**
 * Whether the environment asks for telemetry: an OTLP endpoint is set and the SDK is not disabled. Off in tests, CI
 * and development without the local stack, where nothing may try to connect.
 *
 * @env OTEL_EXPORTER_OTLP_ENDPOINT
 * @env OTEL_SDK_DISABLED
 */
export function telemetryEnabled(env: Environment): boolean {
  return Boolean(env.OTEL_EXPORTER_OTLP_ENDPOINT?.trim()) && env.OTEL_SDK_DISABLED?.trim().toLowerCase() !== "true";
}
