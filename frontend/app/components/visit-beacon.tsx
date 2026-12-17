/**
 * Reports each page view to the site's server (POST /visita, resources/visit.ts) when the pages come from the CDN
 * cache and never reach it (NEXO_CACHE_BORDA). Sends only the path and, on the first page, `document.referrer`; the
 * server keeps the referrer only when it points to another site, as before. Without JavaScript, the view is not
 * counted.
 *
 * @module ~/components/visit-beacon
 * @layer presentation
 */
import { useEffect, useRef } from "react";
import { useLocation } from "react-router";

interface VisitBeaconProps {
  /** On only with the edge cache; otherwise the server counts the pages it serves (lib/visits.server.ts). */
  enabled: boolean;
}

/** Sends one beacon per page view (path or query change); renders nothing. */
export function VisitBeacon({ enabled }: VisitBeaconProps) {
  const { pathname, search } = useLocation();
  const first = useRef(true);

  useEffect(() => {
    if (!enabled) return;
    // Only the first page of the visit came from another site; the next ones are navigation within the site.
    const referer = first.current ? document.referrer : "";
    first.current = false;
    const body = JSON.stringify({ pagina: pathname, referer });
    if (typeof navigator.sendBeacon === "function") navigator.sendBeacon("/visita", body);
    else void fetch("/visita", { method: "POST", body, keepalive: true }).catch(() => {});
  }, [enabled, pathname, search]);

  return null;
}
