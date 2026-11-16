import { Links, Meta, Outlet, Scripts, ScrollRestoration, useMatches, useRouteLoaderData } from "react-router";

import type { Route } from "./+types/root";
import "@fontsource-variable/ibm-plex-sans/wdth.css";
import "@fontsource/ibm-plex-mono/400.css";
import "@fontsource/ibm-plex-mono/500.css";
import "@fontsource/ibm-plex-serif/400.css";
import "@fontsource/ibm-plex-serif/400-italic.css";
import "@fontsource/ibm-plex-serif/600.css";
import "./app.css";
import { RouteError } from "./components/estados";
import { Sidebar, ProgressBar, MobileHeader, BottomNav, ServiceWorkerRegistrar, Footer, THEME_SCRIPT } from "./components/layout";
import { TEXT_SIZE_SCRIPT } from "./lib/exibicao";
import { config } from "./lib/config.server";
import { countVisit } from "./lib/visitas.server";
import { keepSession, requestUser } from "./lib/conta.server";
import { limitPages, rejectIfLimited } from "./lib/limite.server";
import { missingReferences } from "./lib/use-referencias";
import { todayInBrasilia } from "./lib/datas";
import type { References } from "./types/referencias";
import { SourceNotice, hasProblem } from "./components/fonte";
import { PageMeta } from "./components/compartilhamento";
import { references, dataStatus, sourceStatus } from "./server/referencias.server";

// A família IBM Plex é servida pelo próprio site (@fontsource): nenhuma requisição a terceiros. Sans (variável em peso e
// largura) no texto, a largura estreita nas tabelas, Mono em códigos e identificadores, Serif no texto dos documentos.
export const links: Route.LinksFunction = () => [
  { rel: "icon", href: "/favicon.ico", sizes: "48x48" },
  { rel: "icon", href: "/favicon-32.png", type: "image/png", sizes: "32x32" },
  { rel: "apple-touch-icon", href: "/apple-touch-icon.png" },
  { rel: "manifest", href: "/manifest.webmanifest" },
];

/**
 * Limite de páginas por visitante (lib/limite.server.ts) e contagem da visita de cada página servida
 * (lib/visitas.server.ts). A recusa (429) é lançada depois da contagem, que só conta respostas 200. Com cookie de
 * sessão, a resposta fica privada e o cookie é renovado ou apagado (lib/conta.server.ts).
 */
export const middleware: Route.MiddlewareFunction[] = [
  ({ request }, nextOne) => keepSession(request, nextOne),
  ({ request }, nextOne) => limitPages(request, nextOne),
  ({ request }, nextOne) => countVisit(request, nextOne),
  ({ request }) => rejectIfLimited(request),
];

/**
 * Dados do rodapé e as referências dos filtros (partidos, UFs, legislaturas...). Vêm uma vez, com o
 * documento, e as páginas leem com `useReferencias`, em vez de cada navegação trazê-las de novo.
 * Se a API estiver fora, a página ainda abre (cada rota mostra o próprio erro).
 * A situação da fonte (Câmara no ar? carga recusada?) vai para o aviso do topo e o indicador do rodapé.
 */
export async function loader({ request }: Route.LoaderArgs) {
  const [situation, refs, source, user] = await Promise.allSettled([dataStatus(), references(), sourceStatus(), requestUser(request)]);
  const updatedAt =
    situation.status === "fulfilled"
      ? (situation.value.cargas
          .map((c) => c.concluidaEm)
          .filter((c): c is string => c != null)
          .sort()
          .at(-1) ?? null)
      : null;
  return {
    atualizadoEm: updatedAt,
    // Para a citação das páginas (ComoCitar): de qual arquivo da Câmara vem cada conjunto, e a data da consulta.
    fontes: situation.status === "fulfilled" ? situation.value.cargas : [],
    hoje: todayInBrasilia(),
    referencias: refs.status === "fulfilled" ? withoutProposalKinds(refs.value) : null,
    fonte: source.status === "fulfilled" ? source.value : null,
    repositorio: config.repositorio,
    apiPublica: config.apiPublica,
    siteUrl: config.siteUrl,
    contas: config.contas,
    emailPrivacidade: config.emailPrivacidade,
    // Só o e-mail vai para a página (cabeçalho); o token fica no cookie HttpOnly.
    usuario: user.status === "fulfilled" && user.value ? { email: user.value.email } : null,
  };
}

/** Os tipos de proposição não aparecem em nenhum filtro: não vão para o navegador. */
function withoutProposalKinds({ tiposProposicao: _, ...used }: References) {
  return used;
}

/**
 * Não recarrega entre páginas, a não ser que as referências tenham faltado no carregamento. Depois de um POST
 * (entrar, sair, trocar o e-mail), recarrega: o cabeçalho mostra a conta.
 */
export function shouldRevalidate({ formMethod }: { formMethod?: string }) {
  return (formMethod != null && formMethod !== "GET") || missingReferences();
}

/**
 * Rotas com handle.moldura === false (gráficos incorporados em outros sites) saem sem cabeçalho, rodapé e aviso
 * da fonte, e com o tema do parâmetro ?tema= quando ele vem (sem ele, o do sistema).
 */
function useEmbedded(): { incorporado: boolean; tema: "claro" | "escuro" | null } {
  const route = useMatches().find((m) => (m.handle as { moldura?: boolean } | undefined)?.moldura === false);
  return { incorporado: !!route, tema: (route?.loaderData as { tema?: "claro" | "escuro" | null } | undefined)?.tema ?? null };
}

export function Layout({ children }: { children: React.ReactNode }) {
  const data = useRouteLoaderData<typeof loader>("root");
  const { incorporado: embedded, tema: theme } = useEmbedded();
  const account = data?.contas ? { email: data.usuario?.email ?? null } : null;
  if (embedded) {
    return (
      <html lang="pt-BR" className={theme === "escuro" ? "incorporado dark" : "incorporado"} suppressHydrationWarning>
        <head>
          <meta charSet="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <meta name="color-scheme" content={theme === "escuro" ? "dark" : theme === "claro" ? "light" : "light dark"} />
          {!theme && <script dangerouslySetInnerHTML={{ __html: THEME_SCRIPT }} />}
          <Meta />
          <Links />
        </head>
        <body className="p-1">
          {children}
          <Scripts />
        </body>
      </html>
    );
  }
  return (
    <html lang="pt-BR" suppressHydrationWarning>
      <head>
        <meta charSet="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1" />
        <meta name="color-scheme" content="light dark" />
        <meta name="theme-color" media="(prefers-color-scheme: light)" content="#0f5737" />
        <meta name="theme-color" media="(prefers-color-scheme: dark)" content="#083626" />
        <meta name="mobile-web-app-capable" content="yes" />
        <meta name="apple-mobile-web-app-capable" content="yes" />
        <meta name="apple-mobile-web-app-title" content="NexoPúblico" />
        <meta name="apple-mobile-web-app-status-bar-style" content="black-translucent" />
        <script dangerouslySetInnerHTML={{ __html: THEME_SCRIPT + TEXT_SIZE_SCRIPT }} />
        <Meta />
        <Links />
      </head>
      <body>
        <ProgressBar />
        <a href="#conteudo" className="sr-only-focavel">
          Pular para o conteúdo
        </a>
        {/* Barra lateral (14,5 rem, 232 px no tamanho padrão do texto, a partir de lg) e a coluna do conteúdo, que corta na horizontal o fundo estendido da
            barra da página (barra-pagina). Conteúdo na largura toda da coluna, alinhado à esquerda; margens de 12 e 24 px. */}
        <div className="min-h-dvh lg:grid lg:grid-cols-[14.5rem_minmax(0,1fr)]">
          <Sidebar conta={account} />
          <div className="flex min-h-dvh min-w-0 flex-col overflow-x-clip pad-inferior">
            <MobileHeader conta={account} />
            {data?.fonte && hasProblem(data.fonte) && (
              <div className="px-3 pt-3 lg:px-6">
                <SourceNotice fonte={data.fonte} />
              </div>
            )}
            <main id="conteudo" className="w-full flex-1 px-3 pt-3 lg:px-6 lg:pt-6">
              {children}
            </main>
            <Footer atualizadoEm={data?.atualizadoEm ?? null} repositorio={data?.repositorio ?? null} fonte={data?.fonte ?? null} />
          </div>
        </div>
        <BottomNav conta={account} />
        <ServiceWorkerRegistrar />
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
      <PageMeta titulo="Erro" indexar={false} />
      <RouteError error={error} />
    </>
  );
}
