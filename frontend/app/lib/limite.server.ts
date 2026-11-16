import { isIPv6 } from "node:net";
import { data } from "react-router";
import { visitorIp } from "./api.server";
import type { Problem } from "./problema";

/**
 * Limite de páginas por visitante no servidor do site (balde de fichas, como o da API): cada visitante tem até
 * RAJADA páginas seguidas, que se recompõem a POR_MINUTO por minuto. Conta o documento e a navegação entre
 * páginas (.data); arquivos estáticos não passam por aqui.
 *
 * Sem ele, um laço de páginas consumiria renderizações no servidor sem limite: as chamadas que o site faz à API
 * em nome do visitante têm limite lá, mas as consultas compartilhadas (cache do site) não.
 *
 * O visitante é o IP do cabeçalho do proxy (NEXO_CABECALHO_IP), com IPv6 por /64. Sem esse cabeçalho (ambiente
 * de desenvolvimento), não há limite. Em memória, por instância.
 *
 * A cada hora, o log recebe os totais de páginas e de recusas, sem nenhum IP (ver registrarNaHora).
 */

const PER_MINUTE = Number(process.env.NEXO_LIMITE_PAGINAS_POR_MINUTO ?? 60);
const BURST = Number(process.env.NEXO_LIMITE_PAGINAS_RAJADA ?? 30);
const CLEAN_ABOVE = 10_000;

type Bucket = { fichas: number; atualizadoEm: number };
const buckets = new Map<string, Bucket>();
let lastCleanup = 0;

/** Segundos de espera das requisições recusadas, entre limitarPaginas e recusarSeLimitado. */
const rejected = new WeakMap<Request, number>();

/**
 * Middleware externo: gasta uma ficha do visitante. Sem ficha, marca a requisição; recusarSeLimitado (mais
 * interno) lança o 429, e na volta este grava Retry-After e no-store na resposta. O cabeçalho é posto aqui
 * porque os headers de um erro lançado em middleware não chegam à resposta da página.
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

/** Middleware interno: lança o 429 da requisição marcada por limitarPaginas, que o ErrorBoundary mostra. */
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

/** Gasta uma ficha do visitante: 0 se havia ficha (ou o visitante é desconhecido); senão, segundos de espera. */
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

/** Acima de LIMPAR_ACIMA_DE visitantes, remove os baldes cheios; no máximo uma vez por segundo. */
function clearIfNeeded(now: number) {
  if (buckets.size <= CLEAN_ABOVE || now - lastCleanup < 1000) return;
  lastCleanup = now;
  for (const [key, bucket] of buckets) {
    rebuild(bucket, now);
    if (bucket.fichas >= BURST) buckets.delete(key);
  }
}

/*
 * Totais por hora, para medir se o limite recusa pessoas que dividem um IP (CGNAT de operadoras, redes de
 * universidades e empresas). Dos endereços recusados, conta quantos navegadores distintos (User-Agent) cada um
 * usou na hora: vários indicam pessoas diferentes atrás do mesmo IP; um só, um único programa ou pessoa. O
 * User-Agent é só um indício: navegadores iguais na mesma versão têm o mesmo valor, e um programa pode variá-lo.
 *
 * Os IPs e User-Agents ficam em memória até o fim da hora e não são escritos. O resumo sai na primeira página
 * da hora seguinte; uma hora sem páginas não gera resumo.
 */
const MAX_KEYS_PER_HOUR = 100_000;
const MAX_BROWSERS = 20;
const HOUR_MS = 3_600_000;

type Hour = {
  inicio: number;
  paginas: number;
  recusadas: number;
  enderecos: Set<string>;
  /** Endereço recusado -> User-Agents usados por ele na hora (até MAXIMO_NAVEGADORES). */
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
  // Os navegadores de um endereço são contados em todas as páginas dele, a partir da primeira recusa.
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

/** IPv4: o endereço; IPv6: o prefixo /64 (os 4 primeiros grupos), como no backend (EnderecoIp). */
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
