import { postInternal } from "./api.server";

/*
 * Request counting for files that are not pages (routes in app/resources/): preview images, sitemaps and
 * feeds. The API infers the platform from the User-Agent (image, sitemap) and accepts only the known feeds;
 * nothing identifies the requester. Fire-and-forget, like visit counting: the response does not depend on the record.
 */

export type AccessKind = "imagem" | "sitemap" | "feed";

export function recordAccess(request: Request, kind: AccessKind, detail?: string) {
  void postInternal("/interno/acessos", {
    tipo: kind,
    detalhe: detail,
    userAgent: (request.headers.get("User-Agent") ?? "").slice(0, 512),
  }).catch(() => {});
}
