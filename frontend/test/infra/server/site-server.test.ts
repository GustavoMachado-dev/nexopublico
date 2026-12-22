import { EventEmitter, once } from "node:events";
import { mkdir, mkdtemp, rm, writeFile } from "node:fs/promises";
import type { Server } from "node:http";
import { createRequire } from "node:module";
import type { AddressInfo } from "node:net";
import { tmpdir } from "node:os";
import path from "node:path";
import { SpanKind } from "@opentelemetry/api";
import { AggregationTemporality, InMemoryMetricExporter } from "@opentelemetry/sdk-metrics";
import { AlwaysOnSampler, InMemorySpanExporter, type ReadableSpan } from "@opentelemetry/sdk-trace";
import type { RequestHandler } from "express";
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from "vitest";
import type { Logger } from "~/core/ports/logger";
import { createLogger } from "~/infra/log/logger.server";
import { closeOnSignals, createSiteApp, listenPort } from "~/infra/server/site-server.server";
import { installTelemetry, type Telemetry } from "~/infra/telemetry/sdk.server";
import { traceFields } from "~/infra/telemetry/trace-context.server";

const ASSET = "/assets/entry.client-Bx1y2z3.js";
const REQUEST_ID = "caddy-0f3a9c2e";

// What a visitor sends that must never reach the log.
const VISITOR_HEADERS = { "User-Agent": "Mozilla/5.0 (SecretAgent)", Cookie: "__Host-nexo_sessao=session-abc123", "X-Real-IP": "203.0.113.7" };
const SECRETS = /termo-secreto|visitante|SecretAgent|session-abc123|203\.0\.113\.7|127\.0\.0\.1|\?/;

/** React Router's place: answers 404 with the request id, as the root middleware returns it. */
const notFound: RequestHandler = (_request, response) => {
  response.setHeader("X-Request-Id", REQUEST_ID);
  response.status(404).send("Página não encontrada");
};

let root: string;
const servers: Server[] = [];

beforeAll(async () => {
  root = await mkdtemp(path.join(tmpdir(), "nexo-site-"));
  await mkdir(path.join(root, "client", "assets"), { recursive: true });
  await writeFile(path.join(root, "client", "assets", path.basename(ASSET)), "console.log(1);");
  await writeFile(path.join(root, "client", "manifest.webmanifest"), "{}");
});

afterEach(() => {
  for (const server of servers.splice(0)) {
    server.closeAllConnections();
    server.close();
  }
});

afterAll(() => rm(root, { recursive: true, force: true }));

function capture() {
  const lines: string[] = [];
  const logger = createLogger({ level: "info", format: "json", context: traceFields, sink: (_level, line) => lines.push(line) });
  return { logger, lines, records: () => lines.map((line) => JSON.parse(line) as Record<string, unknown>) };
}

function start(logger: Logger): Promise<Server> {
  const app = createSiteApp({
    clientDirectory: path.join(root, "client"),
    publicPath: "/",
    publicDirectory: path.join(root, "public"),
    handler: notFound,
    logger,
  });
  return new Promise((resolve) => {
    const server = app.listen(0, "127.0.0.1", () => resolve(server));
    servers.push(server);
  });
}

function urlOf(server: Server, pathname: string): string {
  return `http://127.0.0.1:${(server.address() as AddressInfo).port}${pathname}`;
}

async function get(server: Server, pathname: string): Promise<Response> {
  const response = await fetch(urlOf(server, pathname), { headers: VISITOR_HEADERS });
  await response.arrayBuffer();
  return response;
}

/** The access record of `pathname`, once the response has closed. */
function recordOf(records: () => Record<string, unknown>[], pathname: string): Promise<Record<string, unknown>> {
  return vi.waitFor(() => {
    const record = records().find((r) => r.event === "http.request" && r.path === pathname);
    if (!record) throw new Error(`no record of ${pathname} yet`);
    return record;
  });
}

describe("the access log", () => {
  it("writes one record with the path, without the query string, and nothing about the visitor", async () => {
    const { logger, lines, records } = capture();
    const server = await start(logger.child("http"));

    const response = await get(server, "/deputados/204554?q=termo-secreto&email=visitante%40example.com");

    expect(response.status).toBe(404);
    expect(await recordOf(records, "/deputados/204554")).toEqual({
      ts: expect.any(String),
      level: "info",
      scope: "http",
      event: "http.request",
      request_id: REQUEST_ID,
      method: "GET",
      path: "/deputados/204554",
      status: 404,
      duration_ms: expect.any(Number),
    });
    expect(lines).toHaveLength(1);
    expect(lines[0]).not.toMatch(SECRETS);
  });

  it("skips the healthcheck, the static files and missing /assets/ files", async () => {
    const { logger, records } = capture();
    const server = await start(logger);

    expect((await get(server, "/robots.txt")).status).toBe(404);
    expect((await get(server, ASSET)).status).toBe(200);
    expect((await get(server, "/manifest.webmanifest")).status).toBe(200);
    expect((await get(server, "/assets/removed-Aa1b2c.js")).status).toBe(404);
    await get(server, "/");

    await recordOf(records, "/");
    expect(records()).toHaveLength(1);
  });
});

describe("the static files", () => {
  it("serve /assets/ with a one-year immutable cache, without X-Powered-By", async () => {
    const server = await start(capture().logger);

    const response = await get(server, ASSET);

    expect(response.headers.get("cache-control")).toBe("public, max-age=31536000, immutable");
    expect(response.headers.has("x-powered-by")).toBe(false);
  });

  it("serve the rest of the client build without a long cache, as react-router-serve did", async () => {
    const server = await start(capture().logger);

    const response = await get(server, "/manifest.webmanifest");

    expect(response.headers.get("cache-control")).toBe("public, max-age=0");
  });
});

describe("closeOnSignals", () => {
  it("closes the server on SIGTERM", async () => {
    const { logger, records } = capture();
    const server = await start(logger);
    const signals = new EventEmitter();
    closeOnSignals(server, logger.child("server"), signals);
    const closed = once(server, "close");

    signals.emit("SIGTERM");

    await closed;
    expect(server.listening).toBe(false);
    expect(records()).toContainEqual(expect.objectContaining({ scope: "server", event: "server.stopping", signal: "SIGTERM" }));
  });
});

describe("listenPort", () => {
  it("takes PORT when it is a port, 3000 otherwise", () => {
    expect(listenPort("8080")).toBe(8080);
    expect(listenPort(undefined)).toBe(3000);
    expect(listenPort("")).toBe(3000);
    expect(listenPort("http")).toBe(3000);
    expect(listenPort("70000")).toBe(3000);
  });
});

describe("with telemetry on", () => {
  const spanExporter = new InMemorySpanExporter();
  let telemetry: Telemetry;

  beforeAll(() => {
    telemetry = installTelemetry({
      spanExporter,
      metricExporter: new InMemoryMetricExporter(AggregationTemporality.CUMULATIVE),
      sampler: new AlwaysOnSampler(),
      metricIntervalMs: 60_000,
    });
    // Required again once the SDK runs: this require is the one the instrumentation hooks to patch node:http.
    createRequire(import.meta.url)("node:http");
  });

  afterAll(() => telemetry.shutdown());

  it("traces the request and writes its trace_id and span_id in the access record", async () => {
    const { logger, records } = capture();
    const server = await start(logger.child("http"));

    await get(server, "/deputados/204554?q=termo-secreto");

    const record = await recordOf(records, "/deputados/204554");
    const span = await vi.waitFor(async (): Promise<ReadableSpan> => {
      await telemetry.forceFlush();
      const found = spanExporter.getFinishedSpans().find((s) => s.kind === SpanKind.SERVER);
      if (!found) throw new Error("server span not exported yet");
      return found;
    });
    expect(record).toMatchObject({ trace_id: span.spanContext().traceId, span_id: span.spanContext().spanId });
  });
});
