import { Links, Meta, Outlet, Scripts, ScrollRestoration, useRouteLoaderData } from "react-router";

import type { Route } from "./+types/root";
import "./app.css";
import { ErroRota } from "./components/estados";
import { BarraProgresso, Cabecalho, Rodape, SCRIPT_TEMA } from "./components/layout";
import { config } from "./lib/config.server";
import { situacaoDados } from "./server/referencias.server";

export const links: Route.LinksFunction = () => [
  { rel: "preconnect", href: "https://fonts.googleapis.com" },
  { rel: "preconnect", href: "https://fonts.gstatic.com", crossOrigin: "anonymous" },
  {
    rel: "stylesheet",
    href: "https://fonts.googleapis.com/css2?family=Inter:opsz,wght@14..32,400..700&display=swap",
  },
  { rel: "icon", href: "/favicon.svg", type: "image/svg+xml" },
];

/** Dados do rodapé. Se a API estiver fora, a página ainda abre (cada rota mostra o próprio erro). */
export async function loader({ request }: Route.LoaderArgs) {
  let atualizadoEm: string | null = null;
  try {
    const situacao = await situacaoDados(request);
    atualizadoEm =
      situacao.cargas
        .map((c) => c.concluidaEm)
        .filter((c): c is string => c != null)
        .sort()
        .at(-1) ?? null;
  } catch {
    // Rodapé sem data; o erro aparece na rota que precisar dos dados.
  }
  return { atualizadoEm, repositorio: config.repositorio, apiPublica: config.apiPublica };
}

/** O rodapé não muda entre páginas: não recarrega a cada navegação. */
export function shouldRevalidate() {
  return false;
}

export function Layout({ children }: { children: React.ReactNode }) {
  const dados = useRouteLoaderData<typeof loader>("root");
  return (
    <html lang="pt-BR" suppressHydrationWarning>
      <head>
        <meta charSet="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1" />
        <meta name="color-scheme" content="light dark" />
        <script dangerouslySetInnerHTML={{ __html: SCRIPT_TEMA }} />
        <Meta />
        <Links />
      </head>
      <body className="flex min-h-dvh flex-col">
        <BarraProgresso />
        <Cabecalho />
        <main id="conteudo" className="mx-auto w-full max-w-[1680px] flex-1 px-4 pt-6 sm:pt-8">
          {children}
        </main>
        <Rodape atualizadoEm={dados?.atualizadoEm ?? null} repositorio={dados?.repositorio ?? null} />
        <ScrollRestoration />
        <Scripts />
      </body>
    </html>
  );
}

export default function App() {
  return <Outlet />;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return (
    <>
      <title>Erro — NexoPúblico</title>
      <ErroRota error={error} />
    </>
  );
}
