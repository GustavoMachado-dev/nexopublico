import { data, Outlet } from "react-router";
import type { Route } from "./+types/layout";
import { pageAddress } from "~/lib/url";

/*
 * Charts to display inside other sites (iframe). The root renders no header or footer on these routes
 * (handle.moldura) and applies the theme requested in ?tema=claro|escuro; without it, the reader's system theme.
 * Caddy allows the iframe only on this path (frame-ancestors). The visit counts as 'incorporado', with the embedding
 * site as the origin.
 */

export const handle = { moldura: false };

export function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  if (pageAddress(request).caminho.replace(/\/$/, "") === "/incorporar") throw data({ title: "Página não encontrada" }, { status: 404 });
  const theme = url.searchParams.get("tema");
  return { tema: theme === "claro" || theme === "escuro" ? theme : null };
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
