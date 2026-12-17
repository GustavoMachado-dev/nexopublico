/**
 * Visit counting, done on the site's server (works without JavaScript). Each successfully served page is sent to
 * the API with the IP and the User-Agent; the API only uses both for the daily hash and stores neither of them.
 * Also sent: the Referer, only when it points to another site (the API stores only the host, as the visit's
 * origin), and the kind: 'incorporado' for /incorporar/ pages (charts shown on another site), 'pagina' otherwise.
 *
 * Counted: GET with a 200 response for a document (HTML) or a navigation (.data). Not counted: prefetches (Purpose /
 * Sec-Purpose: prefetch), errors, redirects, pages reopened from the browser cache (they never get here) and the
 * resource routes in app/resources/ (robots, sitemap, images, feeds), which the root middleware also sees.
 *
 * With the edge cache on (NEXO_CACHE_BORDA), pages served by the CDN never reach this server: the browser reports
 * each view instead (components/visit-beacon.tsx → resources/visit.ts → notifyVisit), and this middleware counts
 * nothing.
 *
 * @module ~/lib/visits.server
 * @layer application
 */
import { backend } from "~/infra/container.server";
import { userAgent, visitorIp } from "~/infra/http/visitor.server";
import { config } from "./config.server";

/**
 * Root middleware: serves the request and, when it was a page view, counts it in the backend without waiting.
 *
 * @param request - The request being served.
 * @param nextOne - The rest of the middleware chain.
 * @returns The response, unchanged.
 * @privacy The IP and User-Agent go to the backend only for the daily hash; neither is stored.
 */
export async function countVisit(request: Request, nextOne: () => Promise<Response>): Promise<Response> {
  const reply = await nextOne();
  if (config.internal && config.edgeCacheSeconds === 0 && shouldCount(request, reply)) {
    notifyVisit(request, new URL(request.url).pathname, request.headers.get("Referer"));
  }
  return reply;
}

/**
 * Sends one page view to the backend without waiting (fire-and-forget: the page does not depend on the record, and a
 * failure here must not affect it).
 *
 * @param request - The request that carries the visitor's IP and User-Agent.
 * @param path - Path of the page viewed; /incorporar/ pages count as 'incorporado'.
 * @param referer - The page's referrer; kept only when it points to another site.
 * @endpoint POST /interno/visitas
 */
export function notifyVisit(request: Request, path: string, referer: string | null): void {
  backend.internal.notify("/interno/visitas", {
    ip: visitorIp(request),
    userAgent: userAgent(request),
    referer: externalReferer(request, referer),
    tipo: path.startsWith("/incorporar/") ? "incorporado" : "pagina",
  });
}

/** The referrer, if it points to another site; navigation within the site is not an origin. */
function externalReferer(request: Request, referer: string | null): string | undefined {
  if (!referer) return undefined;
  try {
    const own = new URL(config.siteUrl ?? request.url).host;
    return new URL(referer).host === own ? undefined : referer.slice(0, 2048);
  } catch {
    return undefined;
  }
}

function shouldCount(request: Request, reply: Response) {
  if (request.method !== "GET" || reply.status !== 200) return false;
  const doc = (reply.headers.get("Content-Type") ?? "").startsWith("text/html");
  if (!doc && !new URL(request.url).pathname.endsWith(".data")) return false;
  const purpose = `${request.headers.get("Purpose") ?? ""} ${request.headers.get("Sec-Purpose") ?? ""}`;
  return !/prefetch|prerender/i.test(purpose);
}
