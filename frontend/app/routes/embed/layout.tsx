/**
 * Charts to display inside other sites (iframe). The root renders no header or footer on these routes
 * (handle.frame) and applies the theme requested in ?tema=claro|escuro; without it, the reader's system theme.
 * Caddy allows the iframe only on this path (frame-ancestors). The visit counts as 'incorporado', with the embedding
 * site as the origin.
 *
 * @module ~/routes/embed/layout
 * @layer presentation
 * @route /incorporar
 */
import { data, Outlet } from "react-router";
import type { Route } from "./+types/layout";
import { pageAddress } from "~/lib/url";

export const handle = { frame: false };

export function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  if (pageAddress(request).path.replace(/\/$/, "") === "/incorporar") throw data({ title: "Página não encontrada" }, { status: 404 });
  const theme = url.searchParams.get("tema");
  return { theme: theme === "claro" || theme === "escuro" ? theme : null };
}

/** The content height is sent to the host page, which can resize the iframe (see Embed). */
const HEIGHT_SCRIPT = `(function(){function enviar(){parent.postMessage({tipo:"nexopublico:altura",altura:document.documentElement.scrollHeight},"*")}addEventListener("load",enviar);addEventListener("resize",enviar)})();`;

export default function EmbeddedLayout() {
  return (
    <>
      <Outlet />
      <script dangerouslySetInnerHTML={{ __html: HEIGHT_SCRIPT }} />
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
