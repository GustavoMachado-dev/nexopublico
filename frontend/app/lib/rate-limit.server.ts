/**
 * Per-visitor page limit on the site's server (token bucket, like the API's): each visitor has up to BURST
 * consecutive pages, refilled at PER_MINUTE per minute. Counts the document and navigation between pages
 * (.data); static files do not go through here.
 *
 * Without it, a page loop would consume server renders without limit: the calls the site makes to the API on
 * the visitor's behalf are limited there, but the shared queries (site cache) are not.
 *
 * The visitor is the IP from the proxy header (NEXO_CABECALHO_IP), with IPv6 by /64. Without that header
 * (development environment), there is no limit. In memory, per instance.
 *
 * Every hour, the log receives the page and rejection totals, without any IP (see recordInHour).
 *
 * @module ~/lib/rate-limit.server
 * @layer infra
 */
import { isIPv6 } from "node:net";
import { data } from "react-router";
import { singleton } from "~/core/singleton";
import { logger } from "~/infra/container.server";
import { userAgent, visitorIp } from "~/infra/http/visitor.server";
import type { Problem } from "./problem";

const PER_MINUTE = Number(process.env.NEXO_LIMITE_PAGINAS_POR_MINUTO ?? 60);
const BURST = Number(process.env.NEXO_LIMITE_PAGINAS_RAJADA ?? 30);
const CLEAN_ABOVE = 10_000;

type Bucket = { tokens: number; updatedAt: number };
// Process singleton: the visitors' buckets survive module re-evaluation in development (core/singleton).
const buckets = singleton("rate-limit.buckets", () => new Map<string, Bucket>());
/** Buckets of the view beacons (POST /visita), apart from the pages': one page view sends one beacon. */
const beaconBuckets = singleton("rate-limit.beacons", () => new Map<string, Bucket>());
/** Last cleanup of each bucket map, so cleaning one does not postpone the other. */
const lastCleanup = new Map<Map<string, Bucket>, number>();

/** Wait seconds of rejected requests, passed from limitPages to rejectIfLimited. */
const rejected = new WeakMap<Request, number>();

/**
 * Outer middleware: spends one of the visitor's tokens. Without a token, it marks the request; rejectIfLimited
 * (further in) throws the 429, and on the way back this one sets Retry-After and no-store on the response. The
 * header is set here because the headers of an error thrown in middleware do not reach the page response.
 */
export async function limitPages(request: Request, nextOne: () => Promise<Response>): Promise<Response> {
  // The view beacon is not a page: it has its own allowance (allowBeacon), and counting it here too would halve
  // the page allowance of every visitor once the edge cache is on.
  if (request.method === "POST" && new URL(request.url).pathname === "/visita") return nextOne();
  const seconds = consume(request);
  recordInHour(request, seconds > 0);
  if (seconds > 0) rejected.set(request, seconds);
  const reply = await nextOne();
  if (seconds > 0) {
    reply.headers.set("Retry-After", String(seconds));
    reply.headers.set("Cache-Control", "no-store");
  }
  return reply;
}

/** Inner middleware: throws the 429 for the request marked by limitPages, which the ErrorBoundary shows. */
export function rejectIfLimited(request: Request) {
  const seconds = rejected.get(request);
  if (seconds === undefined) return;
  throw data<Problem>(
    {
      title: "Limite de páginas atingido",
      status: 429,
      limite: "paginas",
      detail: `Este endereço IP passou de ${PER_MINUTE} páginas por minuto (até ${BURST} seguidas).`,
      retryAfter: seconds,
    },
    { status: 429 },
  );
}

/**
 * Spends one of the visitor's view-beacon tokens (resources/visit.ts), at the same rate as the pages: without it, a
 * loop of beacons would inflate the page views and keep the backend busy. False when the visitor has none left.
 */
export function allowBeacon(request: Request): boolean {
  return consume(request, beaconBuckets) === 0;
}

/** Spends one of the visitor's tokens: 0 if a token was available (or the visitor is unknown); else wait seconds. */
function consume(request: Request, from: Map<string, Bucket> = buckets): number {
  const ip = visitorIp(request);
  if (!ip) return 0;
  const now = Date.now();
  clearIfNeeded(from, now);
  const key = ipKey(ip);
  const bucket = from.get(key) ?? { tokens: BURST, updatedAt: now };
  rebuild(bucket, now);
  from.set(key, bucket);
  if (bucket.tokens >= 1) {
    bucket.tokens -= 1;
    return 0;
  }
  return Math.max(1, Math.ceil((1 - bucket.tokens) / (PER_MINUTE / 60)));
}

function rebuild(bucket: Bucket, now: number) {
  const seconds = (now - bucket.updatedAt) / 1000;
  bucket.tokens = Math.min(BURST, bucket.tokens + (seconds * PER_MINUTE) / 60);
  bucket.updatedAt = now;
}

/** Above CLEAN_ABOVE visitors, removes the full buckets; at most once per second. */
function clearIfNeeded(from: Map<string, Bucket>, now: number) {
  if (from.size <= CLEAN_ABOVE || now - (lastCleanup.get(from) ?? 0) < 1000) return;
  lastCleanup.set(from, now);
  for (const [key, bucket] of from) {
    rebuild(bucket, now);
    if (bucket.tokens >= BURST) from.delete(key);
  }
}

/**
 * Hourly totals, to measure whether the limit rejects people sharing an IP (carrier CGNAT, university and
 * company networks). For the rejected addresses, counts how many distinct browsers (User-Agent) each one used in
 * the hour: several suggest different people behind the same IP; just one, a single program or person. The
 * User-Agent is only a hint: identical browsers on the same version share the value, and a program can vary it.
 *
 * The IPs and User-Agents stay in memory until the end of the hour and are never written. The summary is emitted
 * on the first page of the next hour; an hour without pages produces no summary.
 */
const MAX_KEYS_PER_HOUR = 100_000;
const MAX_BROWSERS = 20;
const HOUR_MS = 3_600_000;

type Hour = {
  start: number;
  pages: number;
  rejected: number;
  addresses: Set<string>;
  /** Rejected address -> User-Agents it used in the hour (up to MAX_BROWSERS). */
  browsers: Map<string, Set<string>>;
};
let hour: Hour | null = null;

function recordInHour(request: Request, rejected: boolean) {
  const ip = visitorIp(request);
  if (!ip) return;
  const start = Math.floor(Date.now() / HOUR_MS) * HOUR_MS;
  if (hour?.start !== start) {
    if (hour) writeSummary(hour);
    hour = { start, pages: 0, rejected: 0, addresses: new Set(), browsers: new Map() };
  }
  const key = ipKey(ip);
  hour.pages += 1;
  if (hour.addresses.size < MAX_KEYS_PER_HOUR) hour.addresses.add(key);
  if (rejected) hour.rejected += 1;
  // An address's browsers are counted on all of its pages, starting from the first rejection.
  let browsers = hour.browsers.get(key);
  if (!browsers && rejected && hour.browsers.size < MAX_KEYS_PER_HOUR) {
    browsers = new Set();
    hour.browsers.set(key, browsers);
  }
  if (browsers && browsers.size < MAX_BROWSERS) {
    browsers.add(userAgent(request));
  }
}

function writeSummary(h: Hour) {
  const byBrowsers = [...h.browsers.values()].map((s) => s.size);
  const withMany = byBrowsers.filter((n) => n >= 2).length;
  const addresses = `${h.addresses.size}${h.addresses.size >= MAX_KEYS_PER_HOUR ? "+" : ""}`;
  logger.child("limite").info("rate_limit.hourly_summary", {
    hour: new Date(h.start).toISOString(),
    pages: h.pages,
    addresses,
    rejected: h.rejected,
    rejectedAddresses: h.browsers.size,
    rejectedWithTwoOrMoreUserAgents: withMany,
  });
}

/** IPv4: the address; IPv6: the /64 prefix (the first 4 groups), as in the backend (IpAddress). */
export function ipKey(ip: string): string {
  if (!isIPv6(ip)) return ip;
  const mapped = /^::ffff:(\d+\.\d+\.\d+\.\d+)$/i.exec(ip);
  if (mapped) return mapped[1];
  const [left, right = ""] = ip.split("::");
  const groups = left ? left.split(":") : [];
  if (ip.includes("::")) {
    const after = right ? right.split(":") : [];
    groups.push(...Array(8 - groups.length - after.length).fill("0"), ...after);
  }
  return (
    groups
      .slice(0, 4)
      .map((g) => g.padStart(4, "0").toLowerCase())
      .join("") + "::/64"
  );
}
