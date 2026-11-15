import { Links, Meta, Outlet, Scripts, ScrollRestoration, useMatches, useRouteLoaderData } from "react-router";

import type { Route } from "./+types/root";
import "@fontsource-variable/ibm-plex-sans/wdth.css";
import "@fontsource/ibm-plex-mono/400.css";
import "@fontsource/ibm-plex-mono/500.css";
import "@fontsource/ibm-plex-serif/400.css";
import "@fontsource/ibm-plex-serif/400-italic.css";
import "@fontsource/ibm-plex-serif/600.css";
import "./app.css";
import { ErroRota } from "./components/estados";
import { BarraLateral, BarraProgresso, CabecalhoMovel, NavInferior, RegistroServiceWorker, Rodape, SCRIPT_TEMA } from "./components/layout";
import { SCRIPT_TAMANHO_TEXTO } from "./lib/exibicao";
import { config } from "./lib/config.server";
import { contarVisita } from "./lib/visitas.server";
import { manterSessao, usuarioDaRequisicao } from "./lib/conta.server";
import { limitarPaginas, recusarSeLimitado } from "./lib/limite.server";
import { faltamReferencias } from "./lib/use-referencias";
import { hojeEmBrasilia } from "./lib/datas";
import type { Referencias } from "./types/referencias";
import { AvisoFonte, temProblema } from "./components/fonte";
import { MetaPagina } from "./components/compartilhamento";
import { referencias, situacaoDados, situacaoFonte } from "./server/referencias.server";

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
  ({ request }, proxima) => manterSessao(request, proxima),
  ({ request }, proxima) => limitarPaginas(request, proxima),
  ({ request }, proxima) => contarVisita(request, proxima),
  ({ request }) => recusarSeLimitado(request),
];

/**
 * Dados do rodapé e as referências dos filtros (partidos, UFs, legislaturas...). Vêm uma vez, com o
 * documento, e as páginas leem com `useReferencias`, em vez de cada navegação trazê-las de novo.
 * Se a API estiver fora, a página ainda abre (cada rota mostra o próprio erro).
 * A situação da fonte (Câmara no ar? carga recusada?) vai para o aviso do topo e o indicador do rodapé.
 */
export async function loader({ request }: Route.LoaderArgs) {
  const [situacao, refs, fonte, usuario] = await Promise.allSettled([situacaoDados(), referencias(), situacaoFonte(), usuarioDaRequisicao(request)]);
  const atualizadoEm =
    situacao.status === "fulfilled"
      ? (situacao.value.cargas
          .map((c) => c.concluidaEm)
          .filter((c): c is string => c != null)
          .sort()
          .at(-1) ?? null)
      : null;
  return {
    atualizadoEm,
    // Para a citação das páginas (ComoCitar): de qual arquivo da Câmara vem cada conjunto, e a data da consulta.
    fontes: situacao.status === "fulfilled" ? situacao.value.cargas : [],
    hoje: hojeEmBrasilia(),
    referencias: refs.status === "fulfilled" ? semTiposProposicao(refs.value) : null,
    fonte: fonte.status === "fulfilled" ? fonte.value : null,
    repositorio: config.repositorio,
    apiPublica: config.apiPublica,
    siteUrl: config.siteUrl,
    contas: config.contas,
    emailPrivacidade: config.emailPrivacidade,
    // Só o e-mail vai para a página (cabeçalho); o token fica no cookie HttpOnly.
    usuario: usuario.status === "fulfilled" && usuario.value ? { email: usuario.value.email } : null,
  };
}

/** Os tipos de proposição não aparecem em nenhum filtro: não vão para o navegador. */
function semTiposProposicao({ tiposProposicao: _, ...usadas }: Referencias) {
  return usadas;
}

/**
 * Não recarrega entre páginas, a não ser que as referências tenham faltado no carregamento. Depois de um POST
 * (entrar, sair, trocar o e-mail), recarrega: o cabeçalho mostra a conta.
 */
export function shouldRevalidate({ formMethod }: { formMethod?: string }) {
  return (formMethod != null && formMethod !== "GET") || faltamReferencias();
}

/**
 * Rotas com handle.moldura === false (gráficos incorporados em outros sites) saem sem cabeçalho, rodapé e aviso
 * da fonte, e com o tema do parâmetro ?tema= quando ele vem (sem ele, o do sistema).
 */
function useIncorporado(): { incorporado: boolean; tema: "claro" | "escuro" | null } {
  const rota = useMatches().find((m) => (m.handle as { moldura?: boolean } | undefined)?.moldura === false);
  return { incorporado: !!rota, tema: (rota?.loaderData as { tema?: "claro" | "escuro" | null } | undefined)?.tema ?? null };
}

export function Layout({ children }: { children: React.ReactNode }) {
  const dados = useRouteLoaderData<typeof loader>("root");
  const { incorporado, tema } = useIncorporado();
  const conta = dados?.contas ? { email: dados.usuario?.email ?? null } : null;
  if (incorporado) {
    return (
      <html lang="pt-BR" className={tema === "escuro" ? "incorporado dark" : "incorporado"} suppressHydrationWarning>
        <head>
          <meta charSet="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <meta name="color-scheme" content={tema === "escuro" ? "dark" : tema === "claro" ? "light" : "light dark"} />
          {!tema && <script dangerouslySetInnerHTML={{ __html: SCRIPT_TEMA }} />}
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
        <script dangerouslySetInnerHTML={{ __html: SCRIPT_TEMA + SCRIPT_TAMANHO_TEXTO }} />
        <Meta />
        <Links />
      </head>
      <body>
        <BarraProgresso />
        <a href="#conteudo" className="sr-only-focavel">
          Pular para o conteúdo
        </a>
        {/* Barra lateral (14,5 rem, 232 px no tamanho padrão do texto, a partir de lg) e a coluna do conteúdo, que corta na horizontal o fundo estendido da
            barra da página (barra-pagina). Conteúdo na largura toda da coluna, alinhado à esquerda; margens de 12 e 24 px. */}
        <div className="min-h-dvh lg:grid lg:grid-cols-[14.5rem_minmax(0,1fr)]">
          <BarraLateral conta={conta} />
          <div className="flex min-h-dvh min-w-0 flex-col overflow-x-clip pad-inferior">
            <CabecalhoMovel conta={conta} />
            {dados?.fonte && temProblema(dados.fonte) && (
              <div className="px-3 pt-3 lg:px-6">
                <AvisoFonte fonte={dados.fonte} />
              </div>
            )}
            <main id="conteudo" className="w-full flex-1 px-3 pt-3 lg:px-6 lg:pt-6">
              {children}
            </main>
            <Rodape atualizadoEm={dados?.atualizadoEm ?? null} repositorio={dados?.repositorio ?? null} fonte={dados?.fonte ?? null} />
          </div>
        </div>
        <NavInferior conta={conta} />
        <RegistroServiceWorker />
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
      <MetaPagina titulo="Erro" indexar={false} />
      <ErroRota error={error} />
    </>
  );
}
