/**
 * Visitor identity as the reverse proxy reports it: the IP from the trusted header and the truncated User-Agent.
 * Only what the backend needs for per-visitor limits and session descriptions; neither value is logged.
 *
 * @module ~/infra/http/visitor.server
 * @layer infra
 */
import { isIP } from "node:net";
import type { Caller } from "~/core/ports/backend";
import { config } from "~/lib/config.server";

/**
 * Visitor's IP, read from the header the reverse proxy overwrites (NEXO_CABECALHO_IP). Without a proxy, the React
 * Router server does not expose the connection IP, and the result is empty. Headers the browser itself can send
 * (like the first IP of X-Forwarded-For) are not used.
 */
export function visitorIp(caller: Pick<Caller, "headers">): string {
  if (!config.ipHeader) return "";
  return (caller.headers.get(config.ipHeader) ?? "").trim().slice(0, 64);
}

/** User-Agent truncated to what the backend stores (session description, daily visit hash). */
export function userAgent(caller: Pick<Caller, "headers">): string {
  return (caller.headers.get("User-Agent") ?? "").slice(0, 512);
}

/**
 * Count key of an IP, as in the backend's IpAddress: IPv4 as it is, IPv6 as its /64 prefix (a provider hands each
 * customer a whole /64, so counting per address would give a fresh quota for each one). Anything else, unchanged.
 */
export function ipKey(ip: string): string {
  if (isIP(ip) !== 6) return ip;
  const mapped = /^::ffff:(\d+\.\d+\.\d+\.\d+)$/i.exec(ip);
  if (mapped) return mapped[1];
  const [head, tail] = ip.includes("::") ? ip.split("::") : [ip, null];
  const left = head ? head.split(":") : [];
  const right = tail ? tail.split(":") : [];
  const groups = tail === null ? left : [...left, ...Array<string>(Math.max(0, 8 - left.length - right.length)).fill("0"), ...right];
  return `${groups
    .slice(0, 4)
    .map((g) => g.padStart(4, "0").toLowerCase())
    .join("")}::/64`;
}
