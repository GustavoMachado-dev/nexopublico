/**
 * Visit counting by the browser, used when the CDN keeps the pages (NEXO_CACHE_BORDA): a page served from the edge
 * never reaches this server, so the page itself reports the view (components/visit-beacon.tsx). The record is the
 * same one lib/visits.server.ts makes: the IP and User-Agent of this request, the Referer when it points to another
 * site, and the kind. Without the edge cache (or without the /interno credential), it answers 404.
 *
 * Only the site's own pages send it (Origin, or Referer, of the site: 403 otherwise), and each visitor has the same
 * per-minute allowance as for pages (lib/rate-limit.server, 429 above it), so a script cannot inflate the counts.
 *
 * @module ~/resources/visit
 * @layer presentation
 * @route /visita
 */
import type { Route } from "./+types/visit";
import { config } from "~/lib/config.server";
import { allowBeacon } from "~/lib/rate-limit.server";
import { notifyVisit } from "~/lib/visits.server";

const NO_STORE = { "Cache-Control": "no-store" };

/** Longest path or referrer accepted, as in the Referer the server forwards. */
const MAX_LENGTH = 2048;

/** Only the beacon's POST exists here: any other method gets 405 with Allow, instead of a framework 400. */
export function loader() {
  return new Response(null, { status: 405, headers: { ...NO_STORE, Allow: "POST" } });
}

/**
 * Receives `{ pagina, referer }` (text sent by navigator.sendBeacon) and counts the view without waiting.
 *
 * @endpoint POST /interno/visitas
 * @privacy The IP and User-Agent go to the backend only for the daily hash; neither is stored.
 */
export async function action({ request }: Route.ActionArgs) {
  if (!config.internal || config.edgeCacheSeconds === 0) return new Response(null, { status: 404, headers: NO_STORE });
  if (!fromTheSite(request)) return new Response(null, { status: 403, headers: NO_STORE });
  if (!allowBeacon(request)) return new Response(null, { status: 429, headers: NO_STORE });
  const view = parse(await request.text());
  if (!view) return new Response(null, { status: 400, headers: NO_STORE });
  notifyVisit(request, view.path, view.referer);
  return new Response(null, { status: 204, headers: NO_STORE });
}

/** The beacon came from a page of the site: its Origin (or, without it, its Referer) is the site's. */
function fromTheSite(request: Request): boolean {
  const expected = new URL(config.siteUrl ?? request.url).origin;
  const sent = request.headers.get("Origin") ?? request.headers.get("Referer");
  try {
    return sent !== null && new URL(sent).origin === expected;
  } catch {
    return false;
  }
}

/** The page's path and referrer, or null when the body is not what the beacon sends. */
function parse(text: string): { path: string; referer: string | null } | null {
  try {
    const { pagina, referer } = JSON.parse(text) as { pagina?: unknown; referer?: unknown };
    if (typeof pagina !== "string" || !pagina.startsWith("/") || pagina.length > MAX_LENGTH) return null;
    return { path: pagina, referer: typeof referer === "string" && referer ? referer.slice(0, MAX_LENGTH) : null };
  } catch {
    return null;
  }
}
