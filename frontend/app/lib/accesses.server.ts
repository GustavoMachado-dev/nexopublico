/**
 * Request counting for files that are not pages (routes in app/resources/): preview images, sitemaps and
 * feeds. The API infers the platform from the User-Agent (image, sitemap) and accepts only the known feeds;
 * nothing identifies the requester. Fire-and-forget, like visit counting: the response does not depend on the record.
 *
 * @module ~/lib/accesses.server
 * @layer application
 */
import { backend } from "~/infra/container.server";
import { userAgent } from "~/infra/http/visitor.server";

/** Kinds of non-page request the backend counts. */
export type AccessKind = "imagem" | "sitemap" | "feed";

/**
 * Counts a request for a file that is not a page (preview image, sitemap, feed). Returns at once.
 *
 * @param request - The request, for its User-Agent (the backend infers the platform from it).
 * @param kind - What was requested.
 * @param detail - Which feed, for feeds.
 * @endpoint POST /interno/acessos
 * @privacy Only the User-Agent is sent; nothing identifies the requester.
 */
export function recordAccess(request: Request, kind: AccessKind, detail?: string) {
  backend.internal.notify("/interno/acessos", { tipo: kind, detalhe: detail, userAgent: userAgent(request) });
}
