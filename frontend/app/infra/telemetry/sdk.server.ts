/**
 * OpenTelemetry SDK of the site's Node server: traces and metrics pushed over OTLP (http/protobuf), configured by the
 * standard OTEL_* variables. Logs are not exported: they stay JSON lines on stdout, carrying trace_id and span_id.
 *
 * Only three instrumentations, chosen for the 4 GB server: incoming HTTP (the server span of every page, named after
 * the route template by root.tsx), undici (Node's fetch, which every call to the backend goes through; it injects the
 * W3C traceparent) and the Node runtime (event loop, heap, GC). Spans leave in batches, metrics once per interval.
 *
 * Privacy (LGPD): the Privacy Policy keeps visitor IPs only in memory. Every span passes through PrivacySpanProcessor,
 * which drops the attributes that could identify a visitor or carry secrets (client address, user agent, query
 * string, full URL, captured headers) before the batch exporter sees it; the HTTP metric views keep only an allowlist
 * of low-cardinality attributes.
 *
 * Runs directly on Node (type stripping), loaded by register.server.ts through `node --import` before the server
 * modules: it imports only npm packages and relative `.ts` files, never `~/`.
 *
 * @module ~/infra/telemetry/sdk.server
 * @layer infra
 */
import { DiagConsoleLogger, DiagLogLevel, context, diag, metrics, propagation, trace, type Attributes, type Context } from "@opentelemetry/api";
import { AsyncLocalStorageContextManager } from "@opentelemetry/context-async-hooks";
import { W3CTraceContextPropagator, diagLogLevelFromString } from "@opentelemetry/core";
import { OTLPMetricExporter } from "@opentelemetry/exporter-metrics-otlp-proto";
import { OTLPTraceExporter } from "@opentelemetry/exporter-trace-otlp-proto";
import { registerInstrumentations } from "@opentelemetry/instrumentation";
import { HttpInstrumentation } from "@opentelemetry/instrumentation-http";
import { RuntimeNodeInstrumentation } from "@opentelemetry/instrumentation-runtime-node";
import { UndiciInstrumentation } from "@opentelemetry/instrumentation-undici";
import { defaultResource, detectResources, envDetector, resourceFromAttributes, serviceInstanceIdDetector } from "@opentelemetry/resources";
import {
  MeterProvider,
  PeriodicExportingMetricReader,
  createAllowListAttributesProcessor,
  type PushMetricExporter,
  type ViewOptions,
} from "@opentelemetry/sdk-metrics";
import {
  AlwaysOffSampler,
  AlwaysOnSampler,
  BatchSpanProcessor,
  ParentBasedSampler,
  TraceIdRatioBasedSampler,
  TracerProvider,
  type ReadableSpan,
  type Sampler,
  type Span,
  type SpanExporter,
  type SpanProcessor,
} from "@opentelemetry/sdk-trace";
import { telemetryEnabled, type Environment } from "./environment.server.ts";

/** Default `service.name`; OTEL_SERVICE_NAME overrides it. */
export const SERVICE_NAME = "nexopublico-frontend";

/**
 * Span attributes that never leave the process: the visitor's address and user agent, the query string and the full
 * URL (url.path and http.route stay), in the current and the legacy semantic conventions.
 */
export const FORBIDDEN_ATTRIBUTES: ReadonlySet<string> = new Set([
  "client.address",
  "client.port",
  "network.peer.address",
  "network.peer.port",
  "network.local.address",
  "network.local.port",
  "user_agent.original",
  "user_agent.synthetic.type",
  "url.full",
  "url.query",
  "url.original",
  "http.url",
  "http.target",
  "http.client_ip",
  "http.user_agent",
  "net.peer.ip",
  "net.peer.port",
  "net.sock.peer.addr",
  "net.sock.peer.port",
  "enduser.id",
]);

/** Prefixes of captured headers (cookies, Authorization, X-Forwarded-For, X-Nexo-*): none is ever exported. */
const FORBIDDEN_PREFIXES = ["http.request.header.", "http.response.header."];

/** Attributes the HTTP duration metrics keep: method, status, route template, scheme, protocol and error type. */
const SERVER_METRIC_ATTRIBUTES = [
  "http.request.method",
  "http.response.status_code",
  "http.route",
  "url.scheme",
  "network.protocol.version",
  "error.type",
];

/** The client metric replaces the route with the backend's address (the internal host name, never a visitor's). */
const CLIENT_METRIC_ATTRIBUTES = [
  "http.request.method",
  "http.response.status_code",
  "server.address",
  "server.port",
  "url.scheme",
  "network.protocol.version",
  "error.type",
];

const DEFAULT_METRIC_INTERVAL_MS = 60_000;

/** Fingerprinted bundles served by express.static: no span, no metric (most requests, nothing to learn). */
const STATIC_ASSETS = "/assets/";

/** What the pipeline exports to and how it samples. */
export interface TelemetryOptions {
  spanExporter: SpanExporter;
  metricExporter: PushMetricExporter;
  sampler: Sampler;
  metricIntervalMs: number;
}

/** A running SDK. */
export interface Telemetry {
  /** Exports what is pending (spans in the batch, the current metrics). */
  forceFlush(): Promise<void>;
  /** Exports what is pending and unregisters everything (instrumentations, providers, context, propagator). */
  shutdown(): Promise<void>;
}

/**
 * Starts the SDK from the standard OTEL_* variables. Without OTEL_EXPORTER_OTLP_ENDPOINT (tests, CI, development
 * without the local stack), or with OTEL_SDK_DISABLED=true, nothing is created and nothing tries to connect.
 *
 * @param env - Variables to read; the OTLP exporters themselves also read OTEL_EXPORTER_OTLP_* from the process.
 * @returns The running SDK, or null when telemetry is off.
 * @env OTEL_EXPORTER_OTLP_ENDPOINT
 * @env OTEL_EXPORTER_OTLP_HEADERS
 * @env OTEL_SERVICE_NAME
 * @env OTEL_RESOURCE_ATTRIBUTES
 * @env OTEL_TRACES_SAMPLER
 * @env OTEL_TRACES_SAMPLER_ARG
 * @env OTEL_METRIC_EXPORT_INTERVAL
 * @env OTEL_LOG_LEVEL
 * @env OTEL_SDK_DISABLED
 */
export function startTelemetry(env: Environment = process.env): Telemetry | null {
  if (!telemetryEnabled(env)) return null;
  // Export failures go to stderr (warn by default): silence would hide a broken collector or credential.
  diag.setLogger(new DiagConsoleLogger(), diagLogLevelFromString(env.OTEL_LOG_LEVEL) ?? DiagLogLevel.WARN);
  return installTelemetry({
    spanExporter: new OTLPTraceExporter(),
    metricExporter: new OTLPMetricExporter(),
    sampler: samplerFromEnv(env),
    metricIntervalMs: positiveNumber(env.OTEL_METRIC_EXPORT_INTERVAL) ?? DEFAULT_METRIC_INTERVAL_MS,
  });
}

/**
 * Registers the global providers, context manager, propagator and instrumentations over the given exporters. Tests
 * call it with in-memory exporters to check the same pipeline production runs.
 *
 * @sideEffects Global OpenTelemetry state and patches of node:http; undone by `shutdown`.
 */
export function installTelemetry(options: TelemetryOptions): Telemetry {
  const resource = defaultResource()
    .merge(resourceFromAttributes({ "service.name": SERVICE_NAME }))
    // service.instance.id tells the Node replicas apart: their cumulative metrics would otherwise collide.
    .merge(detectResources({ detectors: [envDetector, serviceInstanceIdDetector] }));

  const tracerProvider = new TracerProvider({
    resource,
    sampler: options.sampler,
    spanProcessors: [new PrivacySpanProcessor(new BatchSpanProcessor({ exporter: options.spanExporter }))],
  });
  const meterProvider = new MeterProvider({
    resource,
    views: metricViews(),
    readers: [new PeriodicExportingMetricReader({ exporter: options.metricExporter, exportIntervalMillis: options.metricIntervalMs })],
  });

  const contextManager = new AsyncLocalStorageContextManager().enable();
  context.setGlobalContextManager(contextManager);
  // Trace context only: baggage from the internet would be forwarded to the backend as is.
  propagation.setGlobalPropagator(new W3CTraceContextPropagator());
  trace.setGlobalTracerProvider(tracerProvider);
  metrics.setGlobalMeterProvider(meterProvider);

  const unregister = registerInstrumentations({
    tracerProvider,
    meterProvider,
    instrumentations: [
      new HttpInstrumentation({
        // Calls to the backend use fetch (undici); node:http only serves the pages, and the OTLP exporter's own
        // requests stay out of the traces.
        disableOutgoingRequestInstrumentation: true,
        ignoreIncomingRequestHook: (request) => request.url?.startsWith(STATIC_ASSETS) ?? false,
      }),
      new UndiciInstrumentation(),
      new RuntimeNodeInstrumentation(),
    ],
  });

  return {
    forceFlush: async () => {
      await Promise.all([tracerProvider.forceFlush(), meterProvider.forceFlush()]);
    },
    shutdown: async () => {
      unregister();
      await Promise.allSettled([tracerProvider.shutdown(), meterProvider.shutdown()]);
      trace.disable();
      metrics.disable();
      propagation.disable();
      context.disable();
    },
  };
}

/**
 * Sampler named by OTEL_TRACES_SAMPLER (the specification's values), with the ratio of OTEL_TRACES_SAMPLER_ARG.
 * The default is parentbased_always_on; an unknown name falls back to it.
 */
export function samplerFromEnv(env: Environment): Sampler {
  const ratio = ratioFrom(env.OTEL_TRACES_SAMPLER_ARG);
  switch (env.OTEL_TRACES_SAMPLER?.trim().toLowerCase()) {
    case "always_on":
      return new AlwaysOnSampler();
    case "always_off":
      return new AlwaysOffSampler();
    case "traceidratio":
      return new TraceIdRatioBasedSampler(ratio);
    case "parentbased_always_off":
      return new ParentBasedSampler({ root: new AlwaysOffSampler() });
    case "parentbased_traceidratio":
      return new ParentBasedSampler({ root: new TraceIdRatioBasedSampler(ratio) });
    default:
      return new ParentBasedSampler({ root: new AlwaysOnSampler() });
  }
}

/**
 * Span processor that hands the next processor a copy of each ended span without the forbidden attributes (on the
 * span and on its events). The copy delegates everything else to the span; the span itself is not changed.
 */
export class PrivacySpanProcessor implements SpanProcessor {
  readonly #next: SpanProcessor;

  constructor(next: SpanProcessor) {
    this.#next = next;
  }

  onStart(span: Span, parentContext: Context): void {
    this.#next.onStart(span, parentContext);
  }

  onEnd(span: ReadableSpan): void {
    this.#next.onEnd(redactSpan(span));
  }

  forceFlush(): Promise<void> {
    return this.#next.forceFlush();
  }

  shutdown(): Promise<void> {
    return this.#next.shutdown();
  }
}

/** Copy of the span whose attributes and event attributes exclude the forbidden keys. */
export function redactSpan(span: ReadableSpan): ReadableSpan {
  return Object.create(span, {
    attributes: { value: allowedAttributes(span.attributes), enumerable: true },
    events: {
      value: span.events.map((event) => (event.attributes ? { ...event, attributes: allowedAttributes(event.attributes) } : event)),
      enumerable: true,
    },
  }) as ReadableSpan;
}

/** Whether an attribute key may be exported. */
export function isAllowedAttribute(key: string): boolean {
  return !FORBIDDEN_ATTRIBUTES.has(key) && !FORBIDDEN_PREFIXES.some((prefix) => key.startsWith(prefix));
}

function allowedAttributes(attributes: Attributes): Attributes {
  return Object.fromEntries(Object.entries(attributes).filter(([key]) => isAllowedAttribute(key)));
}

function metricViews(): ViewOptions[] {
  return [
    { instrumentName: "http.server.request.duration", attributesProcessors: [createAllowListAttributesProcessor(SERVER_METRIC_ATTRIBUTES)] },
    { instrumentName: "http.client.request.duration", attributesProcessors: [createAllowListAttributesProcessor(CLIENT_METRIC_ATTRIBUTES)] },
  ];
}

function ratioFrom(value: string | undefined): number {
  const ratio = Number(value?.trim() || "1");
  return Number.isFinite(ratio) && ratio >= 0 && ratio <= 1 ? ratio : 1;
}

function positiveNumber(value: string | undefined): number | undefined {
  const n = Number(value?.trim());
  return Number.isFinite(n) && n > 0 ? n : undefined;
}
