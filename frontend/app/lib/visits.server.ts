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
 * @endpoint POST /interno/visitas
 * @privacy The IP and User-Agent go to the backend only for the daily hash; neither is stored.
 */
export async function countVisit(request: Request, nextOne: () => Promise<Response>): Promise<Response> {
  const reply = await nextOne();
  if (config.internal && shouldCount(request, reply)) {
    // Fire-and-forget: the page does not depend on the record, and a failure here must not affect it.
    backend.internal.notify("/interno/visitas", {
      ip: visitorIp(request),
      userAgent: userAgent(request),
      referer: externalReferer(request),
      tipo: new URL(request.url).pathname.startsWith("/incorporar/") ? "incorporado" : "pagina",
    });
  }
  return reply;
}

/** The Referer, if it points to another site; navigation within the site is not an origin. */
function externalReferer(request: Request): string | undefined {
  const referer = request.headers.get("Referer");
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
