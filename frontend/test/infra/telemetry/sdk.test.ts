import { createRequire } from "node:module";
import type { IncomingHttpHeaders, IncomingMessage, Server, ServerResponse } from "node:http";
import type { AddressInfo } from "node:net";
import { SpanKind, trace } from "@opentelemetry/api";
import { AggregationTemporality, InMemoryMetricExporter, type MetricData } from "@opentelemetry/sdk-metrics";
import { AlwaysOnSampler, InMemorySpanExporter, type ReadableSpan } from "@opentelemetry/sdk-trace";
import { afterAll, beforeAll, describe, expect, it, vi } from "vitest";
import { createLogger } from "~/infra/log/logger.server";
import { isAllowedAttribute, installTelemetry, samplerFromEnv, startTelemetry, type Telemetry } from "~/infra/telemetry/sdk.server";
import { nameServerSpan, traceFields } from "~/infra/telemetry/trace-context.server";

// node:http through require: the HTTP instrumentation patches it when it is required, as express does in production.
const http = createRequire(import.meta.url)("node:http") as typeof import("node:http");

const INCOMING_TRACE = "0af7651916cd43dd8448eb211c80319c";
const INCOMING_PARENT = "b7ad6b7169203331";

// Everything below identifies a visitor or is a secret: none of it may appear in an exported span or metric.
const VISITOR_HEADERS = {
  traceparent: `00-${INCOMING_TRACE}-${INCOMING_PARENT}-01`,
  "user-agent": "Mozilla/5.0 (SecretAgent)",
  cookie: "__Host-nexo_sessao=session-abc123",
  authorization: "Bearer token-xyz789",
  "x-forwarded-for": "203.0.113.7",
  "x-real-ip": "198.51.100.9",
  "cf-connecting-ip": "192.0.2.4",
  "x-request-id": "caddy-0f3a9c2e",
};
const SECRETS = [
  "SecretAgent",
  "session-abc123",
  "token-xyz789",
  "203.0.113.7",
  "198.51.100.9",
  "192.0.2.4",
  "visitante",
  "termo-secreto",
  "c2VjcmV0",
];

/** The Spring backend: answers and keeps the headers it received. */
function startBackend(received: IncomingHttpHeaders[]): Promise<Server> {
  return listen(
    http.createServer((request, response) => {
      received.push(request.headers);
      response.setHeader("Content-Type", "application/json");
      response.end("{}");
    }),
  );
}

function listen(server: Server): Promise<Server> {
  return new Promise((resolve) => server.listen(0, "127.0.0.1", () => resolve(server)));
}

function urlOf(server: Server): string {
  return `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
}

/** A visitor's request, through node:http (not traced: outgoing node:http is off) so the headers go exactly as written. */
function visit(server: Server, path: string): Promise<number> {
  return new Promise((resolve, reject) => {
    const request = http.get(`${urlOf(server)}${path}`, { headers: VISITOR_HEADERS }, (response) => {
      response.resume();
      response.on("end", () => resolve(response.statusCode ?? 0));
    });
    request.on("error", reject);
  });
}

describe("startTelemetry without an OTLP endpoint", () => {
  it("creates nothing, so nothing is recorded or exported", () => {
    expect(startTelemetry({})).toBeNull();
    expect(startTelemetry({ OTEL_EXPORTER_OTLP_ENDPOINT: "http://localhost:4318", OTEL_SDK_DISABLED: "true" })).toBeNull();
    expect(trace.getTracer("test").startSpan("probe").isRecording()).toBe(false);
  });

  it("leaves the process untouched when the server starts through register.server", async () => {
    vi.stubEnv("OTEL_EXPORTER_OTLP_ENDPOINT", "");
    await import("~/infra/telemetry/register.server");
    expect(trace.getTracer("test").startSpan("probe").isRecording()).toBe(false);
    vi.unstubAllEnvs();
  });
});

describe("samplerFromEnv", () => {
  it("reads the specification's sampler names and ratio", () => {
    expect(samplerFromEnv({ OTEL_TRACES_SAMPLER: "parentbased_traceidratio", OTEL_TRACES_SAMPLER_ARG: "0.2" }).toString()).toMatch(
      /^ParentBased\{root=TraceIdRatioBased\{0\.2\}/,
    );
    expect(samplerFromEnv({}).toString()).toMatch(/^ParentBased\{root=AlwaysOnSampler/);
    expect(samplerFromEnv({ OTEL_TRACES_SAMPLER: "traceidratio", OTEL_TRACES_SAMPLER_ARG: "7" }).toString()).toBe("TraceIdRatioBased{1}");
  });
});

describe("isAllowedAttribute", () => {
  it("drops addresses, user agent, query, full URL and captured headers", () => {
    for (const key of ["client.address", "network.peer.address", "user_agent.original", "url.query", "url.full", "http.request.header.cookie"]) {
      expect(isAllowedAttribute(key)).toBe(false);
    }
    for (const key of ["http.route", "url.path", "http.request.method", "http.response.status_code", "server.address"]) {
      expect(isAllowedAttribute(key)).toBe(true);
    }
  });
});

describe("the telemetry pipeline", () => {
  const spanExporter = new InMemorySpanExporter();
  const metricExporter = new InMemoryMetricExporter(AggregationTemporality.CUMULATIVE);
  const received: IncomingHttpHeaders[] = [];
  const lines: string[] = [];
  const logger = createLogger({ level: "info", format: "json", context: traceFields, sink: (_level, line) => lines.push(line) });
  let telemetry: Telemetry;
  let backend: Server;
  let site: Server;

  beforeAll(async () => {
    telemetry = installTelemetry({ spanExporter, metricExporter, sampler: new AlwaysOnSampler(), metricIntervalMs: 60_000 });
    // Required again once the SDK runs: this require is the one the instrumentation hooks to patch node:http.
    createRequire(import.meta.url)("node:http");
    backend = await startBackend(received);
    // The site's server as react-router-serve runs it: the root middleware names the span, a loader logs and calls
    // the backend with the internal credential and the visitor's IP.
    site = await listen(
      http.createServer(async (_request: IncomingMessage, response: ServerResponse) => {
        nameServerSpan("deputados/:id");
        logger.info("page.served");
        const reply = await fetch(`${urlOf(backend)}/api/deputados/204554?email=visitante%40example.com&token=token-xyz789`, {
          headers: { Authorization: "Basic c2VjcmV0", "X-Nexo-Visitante": "203.0.113.7", "User-Agent": "Mozilla/5.0 (SecretAgent)" },
        });
        await reply.text();
        response.end("ok");
      }),
    );
    expect(await visit(site, "/deputados/204554?q=termo-secreto")).toBe(200);
  });

  afterAll(async () => {
    for (const server of [site, backend]) {
      server.closeAllConnections();
      server.close();
    }
    await telemetry.shutdown();
  });

  async function exported(): Promise<{ server: ReadableSpan; client: ReadableSpan; spans: ReadableSpan[] }> {
    return vi.waitFor(async () => {
      await telemetry.forceFlush();
      const spans = spanExporter.getFinishedSpans();
      const server = spans.find((span) => span.kind === SpanKind.SERVER && span.attributes["url.path"] === "/deputados/204554");
      const client = spans.find((span) => span.kind === SpanKind.CLIENT);
      if (!server || !client) throw new Error("spans not exported yet");
      return { server, client, spans };
    });
  }

  it("continues the incoming trace and names the server span after the route template", async () => {
    const { server } = await exported();
    expect(server.name).toBe("GET /deputados/:id");
    expect(server.attributes["http.route"]).toBe("/deputados/:id");
    expect(server.spanContext().traceId).toBe(INCOMING_TRACE);
    expect(server.parentSpanContext?.spanId).toBe(INCOMING_PARENT);
  });

  it("propagates the W3C traceparent to the backend from the fetch span", async () => {
    const { server, client } = await exported();
    expect(client.parentSpanContext?.spanId).toBe(server.spanContext().spanId);
    expect(received.at(-1)?.traceparent).toBe(`00-${INCOMING_TRACE}-${client.spanContext().spanId}-01`);
  });

  it("exports no visitor address, user agent, header, query string or secret in any span", async () => {
    const { spans } = await exported();
    for (const span of spans) {
      expect(Object.keys(span.attributes).filter((key) => !isAllowedAttribute(key))).toEqual([]);
      const text = JSON.stringify({ name: span.name, attributes: span.attributes, events: span.events });
      for (const secret of SECRETS) expect(text).not.toContain(secret);
    }
  });

  it("removes what the instrumentations recorded, leaving the span itself unchanged", async () => {
    const { server } = await exported();
    // The exported span is a view over the SDK's span (its prototype), which still holds the raw attributes.
    const original = Object.getPrototypeOf(server) as ReadableSpan;
    expect(original.attributes).toMatchObject({
      "client.address": "203.0.113.7",
      "user_agent.original": "Mozilla/5.0 (SecretAgent)",
      "url.query": "q=termo-secreto",
    });
    expect(server.attributes).not.toHaveProperty("client.address");
    expect(server.attributes).toMatchObject({ "url.path": "/deputados/204554", "http.request.method": "GET" });
  });

  it("records the HTTP metrics by route template, method and status only", async () => {
    await telemetry.forceFlush();
    const metrics: MetricData[] = metricExporter
      .getMetrics()
      .flatMap((resource) => resource.scopeMetrics)
      .flatMap((scope) => scope.metrics);
    const named = (name: string) => metrics.find((metric) => metric.descriptor.name === name);
    const server = named("http.server.request.duration");
    expect(server?.dataPoints.map((point) => point.attributes)).toContainEqual(
      expect.objectContaining({ "http.route": "/deputados/:id", "http.request.method": "GET", "http.response.status_code": 200 }),
    );
    expect(named("http.client.request.duration")).toBeDefined();
    expect(metrics.some((metric) => metric.descriptor.name.startsWith("nodejs.eventloop"))).toBe(true);
    const text = JSON.stringify(metrics);
    for (const secret of SECRETS) expect(text).not.toContain(secret);
  });

  it("writes the trace_id and span_id of the server span in the request's log records", async () => {
    const { server } = await exported();
    expect(JSON.parse(lines[0])).toMatchObject({
      event: "page.served",
      trace_id: server.spanContext().traceId,
      span_id: server.spanContext().spanId,
    });
  });
});
