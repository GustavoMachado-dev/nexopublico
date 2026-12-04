/**
 * Measuring proxy between the site's server and the API: forwards every request unchanged and records what reaches
 * the backend — requests in flight (peak and time-weighted average), upstream latency and the count per kind of call.
 * It adds the same small overhead to any frontend version under test, so comparisons between versions stay fair.
 *
 * Usage: node proxy.mjs --listen 8090 --target http://localhost:8080
 * Stats: GET /__stats (JSON) · reset: GET /__reset
 *
 * @module tools/bench/proxy
 */
import http from "node:http";
import process from "node:process";

const option = (name, fallback) => {
  const i = process.argv.indexOf(`--${name}`);
  return i >= 0 ? process.argv[i + 1] : fallback;
};
const listen = Number(option("listen", "8090"));
const target = new URL(option("target", "http://localhost:8080"));
const agent = new http.Agent({ keepAlive: true, maxSockets: Infinity });

/** Sampling period of the in-flight count, for the time-weighted average. */
const SAMPLE_MS = 20;

let state;
function reset() {
  state = { inFlight: 0, peak: 0, total: 0, byKind: {}, latencies: [], samples: [], startedAt: Date.now() };
}
reset();

setInterval(() => state.samples.push(state.inFlight), SAMPLE_MS).unref();

/** Kind of call, by path: visit/access counting, other internal routes, admin or the public API. */
function kindOf(path) {
  if (path.startsWith("/interno/visitas")) return "visits";
  if (path.startsWith("/interno/acessos")) return "accesses";
  if (path.startsWith("/interno")) return "internal";
  if (path.startsWith("/admin")) return "admin";
  return "api";
}

const percentile = (sorted, p) => (sorted.length ? sorted[Math.min(sorted.length - 1, Math.floor((p / 100) * sorted.length))] : 0);

function stats() {
  const latencies = [...state.latencies].sort((a, b) => a - b);
  const samples = state.samples;
  const round = (v) => Math.round(v * 10) / 10;
  return {
    seconds: round((Date.now() - state.startedAt) / 1000),
    total: state.total,
    byKind: state.byKind,
    peakInFlight: state.peak,
    meanInFlight: round(samples.reduce((a, b) => a + b, 0) / (samples.length || 1)),
    p95InFlight: percentile(
      [...samples].sort((a, b) => a - b),
      95,
    ),
    upstreamMs: { p50: round(percentile(latencies, 50)), p95: round(percentile(latencies, 95)), p99: round(percentile(latencies, 99)) },
  };
}

http
  .createServer((request, response) => {
    if (request.url === "/__stats") return response.end(JSON.stringify(stats()));
    if (request.url === "/__reset") {
      reset();
      return response.end("ok");
    }
    const started = performance.now();
    let finished = false;
    const done = () => {
      if (finished) return;
      finished = true;
      state.inFlight--;
      state.latencies.push(performance.now() - started);
    };
    state.inFlight++;
    state.total++;
    state.peak = Math.max(state.peak, state.inFlight);
    const kind = kindOf(request.url ?? "");
    state.byKind[kind] = (state.byKind[kind] ?? 0) + 1;

    const upstream = http.request(
      { host: target.hostname, port: target.port, method: request.method, path: request.url, headers: request.headers, agent },
      (reply) => {
        response.writeHead(reply.statusCode ?? 502, reply.headers);
        reply.pipe(response);
        reply.on("end", done);
      },
    );
    upstream.on("error", () => {
      if (!response.headersSent) response.writeHead(502);
      response.end();
      done();
    });
    response.on("close", done);
    request.pipe(upstream);
  })
  .listen(listen, () => console.log(`proxy :${listen} → ${target.origin}`));
