/**
 * Route announcer: after a client-side navigation to another page, moves focus to the page heading and announces
 * the new title, as a full page load would.
 *
 * @module ~/components/route-announcer
 * @layer presentation
 */
import { useEffect, useRef, useState } from "react";
import { useLocation } from "react-router";

/**
 * Where focus goes after a navigation: the element named by the hash, else the first h1 of the content, else the
 * content itself. `null` when focus should stay where it is: on an in-page tab (a link inside a nav of the content)
 * that is still on the page, as tabs keep focus on the tab just chosen.
 *
 * @param doc - The current document.
 * @param hash - The location hash ("#metodologia" or "").
 */
export function focusTarget(doc: Document, hash: string): HTMLElement | null {
  const active = doc.activeElement;
  if (active && active !== doc.body && active.isConnected && active.closest("main nav")) return null;
  const named = hash.length > 1 ? doc.getElementById(decodeURIComponent(hash.slice(1))) : null;

  return named ?? doc.querySelector<HTMLElement>("main h1") ?? doc.getElementById("conteudo");
}

/**
 * Persistent polite live region (present in the server HTML, so screen readers already watch it) that receives the
 * page title on every pathname change. Search-only changes (filters, pagination) and the first load are left alone.
 */
export function RouteAnnouncer() {
  const { pathname, hash } = useLocation();
  const previous = useRef(pathname);
  const [message, setMessage] = useState("");

  useEffect(() => {
    if (previous.current === pathname) return;
    previous.current = pathname;
    // Cleared first: two pages with the same title would otherwise not be announced again.
    setMessage("");
    // Next task: the new page's <title> and heading are committed, and the scroll restoration has run.
    const wait = setTimeout(() => {
      const target = focusTarget(document, hash);
      if (target) {
        if (!target.matches("a[href], button, input, select, textarea, [tabindex]")) target.tabIndex = -1;
        target.focus({ preventScroll: true });
      }
      setMessage(document.title);
    }, 100);
    return () => clearTimeout(wait);
  }, [pathname, hash]);

  return (
    <div className="sr-only" aria-live="polite" aria-atomic="true">
      {message}
    </div>
  );
}
