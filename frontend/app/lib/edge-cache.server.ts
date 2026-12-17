/**
 * Cache policy of the pages for the CDN in front of the site (Cloudflare). The public pages only change with the data
 * loads, so with NEXO_CACHE_BORDA the CDN may keep each page for that many seconds (`s-maxage`) and serve it without
 * reaching this server; the backend purges the CDN at the end of each load (NEXO_CLOUDFLARE_*). Browsers always
 * revalidate (`max-age=0`).
 *
 * A response that already carries a Cache-Control keeps it: the panel, files, feeds and a proposal still waiting for
 * the Chamber. Personal pages are made private by lib/account.server.ts, the middleware around this one, which wins.
 * Any other response that is not a successful page gets `no-store`, with or without the edge cache, so an error page
 * or a 503 from load shedding is never kept by a proxy. A 304 is left as it is: a cache copies its headers onto the
 * stored response, so `no-store` there would drop a cached image or feed on every revalidation.
 *
 * @module ~/lib/edge-cache.server
 * @layer application
 */
import { config } from "./config.server";

/** Seconds a stale page may still be served while the CDN fetches the new one in the background. */
const STALE_SECONDS = 600;

/**
 * Cache-Control of a public page kept at the edge.
 *
 * @param seconds - How long the CDN may keep the page (NEXO_CACHE_BORDA).
 */
export function edgePolicy(seconds: number): string {
  return `public, max-age=0, s-maxage=${seconds}, stale-while-revalidate=${STALE_SECONDS}`;
}

/**
 * Root middleware: serves the request and sets the response's Cache-Control when the route did not set one.
 *
 * @param request - The request being served.
 * @param nextOne - The rest of the middleware chain.
 * @returns The response, with Cache-Control when it was missing.
 */
export async function cacheAtEdge(request: Request, nextOne: () => Promise<Response>): Promise<Response> {
  const reply = await nextOne();
  if (reply.status === 304 || reply.headers.has("Cache-Control")) return reply;
  if (reply.status !== 200) reply.headers.set("Cache-Control", "no-store");
  else if (config.edgeCacheSeconds > 0 && shareable(request, reply)) reply.headers.set("Cache-Control", edgePolicy(config.edgeCacheSeconds));
  return reply;
}

/** A page anyone may receive: a read (GET or HEAD) that sets no cookie. */
function shareable(request: Request, reply: Response) {
  return (request.method === "GET" || request.method === "HEAD") && !reply.headers.has("Set-Cookie");
}
