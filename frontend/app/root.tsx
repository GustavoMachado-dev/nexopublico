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

// The IBM Plex family is served by the site itself (@fontsource): no third-party requests. Sans (variable in weight and
// width) for body text, the condensed width in tables, Mono for codes and identifiers, Serif for document text.
export const links: Route.LinksFunction = () => [
  { rel: "icon", href: "/favicon.ico", sizes: "48x48" },
  { rel: "icon", href: "/favicon-32.png", type: "image/png", sizes: "32x32" },
  { rel: "apple-touch-icon", href: "/apple-touch-icon.png" },
  { rel: "manifest", href: "/manifest.webmanifest" },
];

/**
 * Per-visitor page limit (lib/limite.server.ts) and visit counting for every page served (lib/visitas.server.ts).
 * The rejection (429) is thrown after counting, which only counts 200 responses. With a session cookie, the response
 * becomes private and the cookie is renewed or deleted (lib/conta.server.ts).
 */
export const middleware: Route.MiddlewareFunction[] = [
  ({ request }, nextOne) => keepSession(request, nextOne),
  ({ request }, nextOne) => limitPages(request, nextOne),
  ({ request }, nextOne) => countVisit(request, nextOne),
  ({ request }) => rejectIfLimited(request),
];

/**
 * Footer data and the filter references (parties, states, legislative terms...). They come once, with the
 * document, and pages read them with `useReferences` instead of every navigation fetching them again.
 * If the API is down, the page still opens (each route shows its own error).
 * The source status (is the Chamber up? was a data load rejected?) feeds the top notice and the footer indicator.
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
    // For page citations (HowToCite): which Chamber file each dataset comes from, and the access date.
    fontes: situation.status === "fulfilled" ? situation.value.cargas : [],
    hoje: todayInBrasilia(),
    referencias: refs.status === "fulfilled" ? withoutProposalKinds(refs.value) : null,
    fonte: source.status === "fulfilled" ? source.value : null,
    repositorio: config.repositorio,
    apiPublica: config.apiPublica,
    siteUrl: config.siteUrl,
    contas: config.contas,
    emailPrivacidade: config.emailPrivacidade,
    // Only the e-mail goes to the page (header); the token stays in the HttpOnly cookie.
    usuario: user.status === "fulfilled" && user.value ? { email: user.value.email } : null,
  };
}

/** Legislative proposal types do not appear in any filter: they are not sent to the browser. */
function withoutProposalKinds({ tiposProposicao: _, ...used }: References) {
  return used;
}

/**
 * Does not reload between pages, unless the references were missing from the load. After a POST (sign in, sign
 * out, change e-mail), it reloads: the header shows the account.
 */
export function shouldRevalidate({ formMethod }: { formMethod?: string }) {
  return (formMethod != null && formMethod !== "GET") || missingReferences();
}

/**
 * Routes with handle.moldura === false (charts embedded in other sites) render without header, footer and source
 * notice, and with the theme from the ?tema= parameter when present (otherwise, the system theme).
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
        {/* Sidebar (14.5 rem, 232 px at the default text size, from lg up) and the content column, which clips
            horizontally the extended background of the page bar (barra-pagina). Content spans the full column width,
            left-aligned; margins of 12 and 24 px. */}
        <div className="min-h-dvh lg:grid lg:grid-cols-[14.5rem_minmax(0,1fr)]">
          <Sidebar account={account} />
          <div className="flex min-h-dvh min-w-0 flex-col overflow-x-clip pad-inferior">
            <MobileHeader account={account} />
            {data?.fonte && hasProblem(data.fonte) && (
              <div className="px-3 pt-3 lg:px-6">
                <SourceNotice source={data.fonte} />
              </div>
            )}
            <main id="conteudo" className="w-full flex-1 px-3 pt-3 lg:px-6 lg:pt-6">
              {children}
            </main>
            <Footer updatedAt={data?.atualizadoEm ?? null} repository={data?.repositorio ?? null} source={data?.fonte ?? null} />
          </div>
        </div>
        <BottomNav account={account} />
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
      <PageMeta titulo="Erro" index={false} />
      <RouteError error={error} />
    </>
  );
}
