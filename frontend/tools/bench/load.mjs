/**
 * Closed-loop load generator: N virtual users request the site's pages in a loop for a fixed time, each waiting for
 * the full response before the next request. Optionally a probe plays an external API client, calling the backend
 * directly at a fixed rate (open loop), to show how the site's load affects the API's other consumers.
 *
 * Usage: node load.mjs --base http://localhost:3102 --users 8 --seconds 45 [--warmup 10] [--accept application/json]
 *          [--paths /,/partidos] [--probe http://localhost:8080/api/deputados?itens=10 --probe-rate 10]
 * Prints a JSON summary: throughput, latency percentiles and status codes (site and probe).
 *
 * @module tools/bench/load
 */
import process from "node:process";

const option = (name, fallback) => {
  const i = process.argv.indexOf(`--${name}`);
  return i >= 0 ? process.argv[i + 1] : fallback;
};

/** Default route mix: the main listings and detail pages, with real ids from the database. */
const DEFAULT_PATHS = [
  "/",
  "/deputados",
  "/deputados/227660",
  "/deputados/227433/votacoes",
  "/partidos",
  "/partidos/36764",
  "/votacoes",
  "/votacoes/2400132-29",
  "/proposicoes",
  "/proposicoes/2646600",
  "/gastos",
  "/fornecedores",
  "/orgaos",
  "/frentes",
  "/sobre",
];

const base = option("base", "http://localhost:3102");
const users = Number(option("users", "8"));
const seconds = Number(option("seconds", "45"));
const warmup = Number(option("warmup", "0"));
const paths = option("paths", DEFAULT_PATHS.join(",")).split(",");
const probe = option("probe", null);
const probeRate = Number(option("probe-rate", "10"));
/** Accept header of the main requests: pages by default; application/json to measure the API itself. */
const accept = option("accept", "text/html");

const percentile = (sorted, p) => (sorted.length ? sorted[Math.min(sorted.length - 1, Math.floor((p / 100) * sorted.length))] : 0);
const round = (v) => Math.round(v * 10) / 10;

/** Latency and status summary of a list of { ms, status } samples. */
function summarize(samples, elapsedSeconds) {
  const ok = samples.filter((s) => s.status >= 200 && s.status < 400);
  const sorted = samples.map((s) => s.ms).sort((a, b) => a - b);
  const statuses = {};
  for (const s of samples) statuses[s.status] = (statuses[s.status] ?? 0) + 1;
  return {
    requests: samples.length,
    throughputPerSecond: round(samples.length / elapsedSeconds),
    successRate: round((ok.length / (samples.length || 1)) * 100),
    ms: {
      mean: round(sorted.reduce((a, b) => a + b, 0) / (sorted.length || 1)),
      p50: round(percentile(sorted, 50)),
      p90: round(percentile(sorted, 90)),
      p95: round(percentile(sorted, 95)),
      p99: round(percentile(sorted, 99)),
      max: round(sorted.at(-1) ?? 0),
    },
    statuses,
  };
}

/** One timed request; the body is read to the end, like a browser would. */
async function timed(url, accept) {
  const started = performance.now();
  try {
    const reply = await fetch(url, { headers: { Accept: accept } });
    await reply.arrayBuffer();
    return { ms: performance.now() - started, status: reply.status };
  } catch {
    return { ms: performance.now() - started, status: "error" };
  }
}

async function phase(durationSeconds, record) {
  const samples = [];
  const deadline = performance.now() + durationSeconds * 1000;
  const user = async (index) => {
    for (let i = index; performance.now() < deadline; i++) {
      const sample = await timed(base + paths[i % paths.length], accept);
      if (record) samples.push(sample);
    }
  };
  await Promise.all(Array.from({ length: users }, (_, i) => user(i)));
  return samples;
}

if (warmup > 0) await phase(warmup, false);

const probeSamples = [];
const probeTimer = probe ? setInterval(() => void timed(probe, "application/json").then((s) => probeSamples.push(s)), 1000 / probeRate) : null;
const started = performance.now();
const samples = await phase(seconds, true);
const elapsed = (performance.now() - started) / 1000;
if (probeTimer) clearInterval(probeTimer);

console.log(
  JSON.stringify({
    base,
    users,
    seconds,
    site: summarize(samples, elapsed),
    probe: probe ? summarize(probeSamples, elapsed) : null,
  }),
);
