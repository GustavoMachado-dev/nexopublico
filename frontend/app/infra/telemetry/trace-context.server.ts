/**
 * The application's side of the traces, through the OpenTelemetry API only: without the SDK (tests, development
 * without the local stack) both functions do nothing.
 *
 * The server span is created by the HTTP instrumentation (sdk.server.ts) before React Router matches the route, so it
 * starts named after the method alone. The root middleware hands it the route template, which becomes its name
 * ("GET /deputados/:id") and the http.route of the duration metric: never the raw path or the query string.
 *
 * @module ~/infra/telemetry/trace-context.server
 * @layer infra
 */
import { context, isSpanContextValid, trace } from "@opentelemetry/api";
import { RPCType, getRPCMetadata } from "@opentelemetry/core";

/** Identifiers of the active span, written in every log record of a traced request. */
export type TraceFields = { readonly trace_id: string; readonly span_id: string };

/**
 * Names the request's server span after the matched route template.
 *
 * @param pattern - Route template as React Router gives it (`deputados/:id`, without the leading slash that http.route
 * carries), not the URL.
 */
export function nameServerSpan(pattern: string): void {
  const metadata = getRPCMetadata(context.active());
  if (metadata?.type === RPCType.HTTP) metadata.route = pattern.startsWith("/") ? pattern : `/${pattern}`;
}

/** trace_id and span_id of the active span; undefined without telemetry or outside a traced request. */
export function traceFields(): TraceFields | undefined {
  const spanContext = trace.getActiveSpan()?.spanContext();
  return spanContext && isSpanContextValid(spanContext) ? { trace_id: spanContext.traceId, span_id: spanContext.spanId } : undefined;
}
