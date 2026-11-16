import { isIPv6 } from "node:net";
import { data } from "react-router";
import { visitorIp } from "./api.server";
import type { Problem } from "./problema";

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
 */

const PER_MINUTE = Number(process.env.NEXO_LIMITE_PAGINAS_POR_MINUTO ?? 60);
const BURST = Number(process.env.NEXO_LIMITE_PAGINAS_RAJADA ?? 30);
const CLEAN_ABOVE = 10_000;

type Bucket = { fichas: number; atualizadoEm: number };
const buckets = new Map<string, Bucket>();
let lastCleanup = 0;

/** Wait seconds of rejected requests, passed from limitPages to rejectIfLimited. */
const rejected = new WeakMap<Request, number>();

/**
 * Outer middleware: spends one of the visitor's tokens. Without a token, it marks the request; rejectIfLimited
 * (further in) throws the 429, and on the way back this one sets Retry-After and no-store on the response. The
 * header is set here because the headers of an error thrown in middleware do not reach the page response.
 */
export async function limitPages(request: Request, nextOne: () => Promise<Response>): Promise<Response> {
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

/** Spends one of the visitor's tokens: 0 if a token was available (or the visitor is unknown); else wait seconds. */
function consume(request: Request): number {
  const ip = visitorIp(request);
  if (!ip) return 0;
  const now = Date.now();
  clearIfNeeded(now);
  const key = ipKey(ip);
  const bucket = buckets.get(key) ?? { fichas: BURST, atualizadoEm: now };
  rebuild(bucket, now);
  buckets.set(key, bucket);
  if (bucket.fichas >= 1) {
    bucket.fichas -= 1;
    return 0;
  }
  return Math.max(1, Math.ceil((1 - bucket.fichas) / (PER_MINUTE / 60)));
}

function rebuild(bucket: Bucket, now: number) {
  const seconds = (now - bucket.atualizadoEm) / 1000;
  bucket.fichas = Math.min(BURST, bucket.fichas + (seconds * PER_MINUTE) / 60);
  bucket.atualizadoEm = now;
}

/** Above CLEAN_ABOVE visitors, removes the full buckets; at most once per second. */
function clearIfNeeded(now: number) {
  if (buckets.size <= CLEAN_ABOVE || now - lastCleanup < 1000) return;
  lastCleanup = now;
  for (const [key, bucket] of buckets) {
    rebuild(bucket, now);
    if (bucket.fichas >= BURST) buckets.delete(key);
  }
}

/*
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
  inicio: number;
  paginas: number;
  recusadas: number;
  enderecos: Set<string>;
  /** Rejected address -> User-Agents it used in the hour (up to MAX_BROWSERS). */
  navegadores: Map<string, Set<string>>;
};
let hour: Hour | null = null;

function recordInHour(request: Request, rejected: boolean) {
  const ip = visitorIp(request);
  if (!ip) return;
  const start = Math.floor(Date.now() / HOUR_MS) * HOUR_MS;
  if (hour?.inicio !== start) {
    if (hour) writeSummary(hour);
    hour = { inicio: start, paginas: 0, recusadas: 0, enderecos: new Set(), navegadores: new Map() };
  }
  const key = ipKey(ip);
  hour.paginas += 1;
  if (hour.enderecos.size < MAX_KEYS_PER_HOUR) hour.enderecos.add(key);
  if (rejected) hour.recusadas += 1;
  // An address's browsers are counted on all of its pages, starting from the first rejection.
  let browsers = hour.navegadores.get(key);
  if (!browsers && rejected && hour.navegadores.size < MAX_KEYS_PER_HOUR) {
    browsers = new Set();
    hour.navegadores.set(key, browsers);
  }
  if (browsers && browsers.size < MAX_BROWSERS) {
    browsers.add((request.headers.get("User-Agent") ?? "").slice(0, 512));
  }
}

function writeSummary(h: Hour) {
  const byBrowsers = [...h.navegadores.values()].map((s) => s.size);
  const withMany = byBrowsers.filter((n) => n >= 2).length;
  const addresses = `${h.enderecos.size}${h.enderecos.size >= MAX_KEYS_PER_HOUR ? "+" : ""}`;
  console.info(
    `[limite] hora=${new Date(h.inicio).toISOString()} paginas=${h.paginas} enderecos=${addresses} ` +
      `recusadas=${h.recusadas} enderecos_recusados=${h.navegadores.size} recusados_com_2_ou_mais_user_agents=${withMany}`,
  );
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
  return groups.slice(0, 4).map((g) => g.padStart(4, "0").toLowerCase()).join("") + "::/64";
}
