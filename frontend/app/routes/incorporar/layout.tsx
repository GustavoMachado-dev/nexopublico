import { data, Outlet } from "react-router";
import type { Route } from "./+types/layout";
import { enderecoDaPagina } from "~/lib/url";

/*
 * Gráficos para exibir dentro de outros sites (iframe). O root não desenha cabeçalho nem rodapé nestas rotas
 * (handle.moldura) e aplica o tema pedido em ?tema=claro|escuro; sem ele, o do sistema do leitor. O Caddy
 * permite o iframe só neste caminho (frame-ancestors). A visita conta como 'incorporado', com o site que
 * incorporou como origem.
 */

export const handle = { moldura: false };

export function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  if (enderecoDaPagina(request).caminho.replace(/\/$/, "") === "/incorporar") throw data({ title: "Página não encontrada" }, { status: 404 });
  const tema = url.searchParams.get("tema");
  return { tema: tema === "claro" || tema === "escuro" ? tema : null };
}

/** A altura do conteúdo vai para a página hospedeira, que pode ajustar o iframe (ver Incorporar). */
const SCRIPT_ALTURA = `(function(){function enviar(){parent.postMessage({tipo:"nexopublico:altura",altura:document.documentElement.scrollHeight},"*")}addEventListener("load",enviar);addEventListener("resize",enviar)})();`;

export default function LayoutIncorporado() {
  return (
    <>
      <Outlet />
      <script dangerouslySetInnerHTML={{ __html: SCRIPT_ALTURA }} />
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
