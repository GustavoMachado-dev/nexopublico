/**
 * Same-origin check for POSTs (CSRF protection beside the cookies' SameSite=Lax), shared by the account forms, the
 * admin panel and the view beacon.
 *
 * @module ~/infra/http/origin.server
 * @layer infra
 */
import { config } from "~/lib/config.server";

/**
 * Whether the request came from a page of the site (NEXO_SITE_URL, or the request's own origin without it). The
 * Origin header decides when present, so `Origin: null` (sandboxed frame, opaque redirect) fails; only without it
 * does the Referer's origin count. Neither header, or one that is not a URL, fails.
 */
export function isSameOrigin(request: Request): boolean {
  const expected = new URL(config.siteUrl ?? request.url).origin;
  const origin = request.headers.get("Origin");
  if (origin !== null) return origin === expected;
  const referer = request.headers.get("Referer");
  if (!referer) return false;
  try {
    return new URL(referer).origin === expected;
  } catch {
    return false;
  }
}
