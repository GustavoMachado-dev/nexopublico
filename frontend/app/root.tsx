/**
 * Root route: the HTML document, the site frame, the middleware chain that every request goes through and the data
 * every page shares (references, source status, footer).
 *
 * @module ~/root
 * @layer presentation
 */
import { Links, Meta, Outlet, Scripts, ScrollRestoration, useMatches, useRouteLoaderData } from "react-router";

import type { Route } from "./+types/root";
import "@fontsource-variable/ibm-plex-sans/wdth.css";
import "@fontsource/ibm-plex-mono/400.css";
import "@fontsource/ibm-plex-mono/500.css";
import "@fontsource/ibm-plex-serif/400.css";
import "@fontsource/ibm-plex-serif/400-italic.css";
import "@fontsource/ibm-plex-serif/600.css";
import "./app.css";
import { RouteError, errorTitle } from "./components/states";
import { describeError } from "./lib/problem";
import { Sidebar, ProgressBar, MobileHeader, BottomNav, ServiceWorkerRegistrar, Footer, THEME_SCRIPT } from "./components/layout";
import { InstallPrompt } from "./components/install-prompt";
import { RouteAnnouncer } from "./components/route-announcer";
import { INSTALL_SCRIPT } from "./lib/install";
import { TEXT_SIZE_SCRIPT } from "./lib/display";
import { config } from "./lib/config.server";
import { countVisit } from "./lib/visits.server";
import { cacheAtEdge } from "./lib/edge-cache.server";
import { VisitBeacon } from "./components/visit-beacon";
import { withRequestContext } from "./infra/request-context.server";
import { nameServerSpan } from "./infra/telemetry/trace-context.server";
import { keepSession, requestUser } from "./lib/account.server";
import { limitPages, rejectIfLimited } from "./lib/rate-limit.server";
import { missingReferences } from "./lib/use-references";
import { todayInBrasilia } from "./lib/dates";
import { latestLoad } from "./lib/citation";
import type { References } from "./types/references";
import { SourceNotice, hasProblem } from "./components/source";
import { PageMeta } from "./components/sharing";
import { references, dataStatus, sourceStatus } from "./server/references.server";

// The IBM Plex family is served by the site itself (@fontsource): no third-party requests. Sans (variable in weight and
// width) for body text, the condensed width in tables, Mono for codes and identifiers, Serif for document text.
export const links: Route.LinksFunction = () => [
  { rel: "icon", href: "/favicon.ico", sizes: "48x48" },
  { rel: "icon", href: "/favicon-32.png", type: "image/png", sizes: "32x32" },
  { rel: "apple-touch-icon", href: "/apple-touch-icon.png" },
  { rel: "manifest", href: "/manifest.webmanifest" },
];

/**
 * The trace's server span takes the route template as its name first (infra/telemetry/trace-context.server.ts). Then
 * the request context (infra/request-context.server.ts): everything after it — loaders, backend calls, logs — shares
 * the request id. Then the per-visitor page limit (lib/rate-limit.server.ts) and visit counting for every page
 * served (lib/visits.server.ts). The rejection (429) is thrown after counting, which only counts 200 responses. With a
 * session cookie, the response becomes private and the cookie is renewed or deleted (lib/account.server.ts); that
 * middleware wraps the cache policy (lib/edge-cache.server.ts), so a personal page is never public.
 */
export const middleware: Route.MiddlewareFunction[] = [
  ({ pattern }) => nameServerSpan(pattern),
  ({ request }, nextOne) => withRequestContext(request, nextOne),
  ({ request }, nextOne) => keepSession(request, nextOne),
  ({ request }, nextOne) => cacheAtEdge(request, nextOne),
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
  const updatedAt = situation.status === "fulfilled" ? latestLoad(situation.value.cargas) : null;
  return {
    updatedAt,
    // For page citations (HowToCite): which Chamber file each dataset comes from, and the access date.
    sources: situation.status === "fulfilled" ? situation.value.cargas : [],
    today: todayInBrasilia(),
    references: refs.status === "fulfilled" ? withoutProposalKinds(refs.value) : null,
    source: source.status === "fulfilled" ? source.value : null,
    repository: config.repository,
    publicApi: config.publicApi,
    siteUrl: config.siteUrl,
    accounts: config.accounts,
    privacyEmail: config.privacyEmail,
    // With the edge cache, the browser reports the page views (components/visit-beacon.tsx).
    visitBeacon: config.internal != null && config.edgeCacheSeconds > 0,
    // Only the e-mail goes to the page (header); the token stays in the HttpOnly cookie.
    user: user.status === "fulfilled" && user.value ? { email: user.value.email } : null,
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
 * Routes with handle.frame === false (charts embedded in other sites) render without header, footer and source
 * notice, and with the theme from the ?tema= parameter when present (otherwise, the system theme).
 */
function useEmbedded(): { embedded: boolean; theme: "claro" | "escuro" | null } {
  const route = useMatches().find((m) => (m.handle as { frame?: boolean } | undefined)?.frame === false);

  return { embedded: !!route, theme: (route?.loaderData as { theme?: "claro" | "escuro" | null } | undefined)?.theme ?? null };
}

interface LayoutProps {
  children: React.ReactNode;
}

export function Layout({ children }: LayoutProps) {
  const data = useRouteLoaderData<typeof loader>("root");
  const { embedded, theme } = useEmbedded();
  const account = data?.accounts ? { email: data.user?.email ?? null } : null;
  if (embedded) {
    return (
      <html lang="pt-BR" className={theme === "escuro" ? "embedded dark" : "embedded"} suppressHydrationWarning>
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
        {/* viewport-fit=cover: with the translucent status bar of the installed app (iPhone), the page starts under the
            clock; the insets (env(safe-area-inset-*)) let the header and the side margins stay clear of it. */}
        <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
        <meta name="color-scheme" content="light dark" />
        <meta name="theme-color" media="(prefers-color-scheme: light)" content="#0f5737" />
        <meta name="theme-color" media="(prefers-color-scheme: dark)" content="#083626" />
        <meta name="mobile-web-app-capable" content="yes" />
        <meta name="apple-mobile-web-app-capable" content="yes" />
        <meta name="apple-mobile-web-app-title" content="NexoPúblico" />
        <meta name="apple-mobile-web-app-status-bar-style" content="black-translucent" />
        <script dangerouslySetInnerHTML={{ __html: THEME_SCRIPT + TEXT_SIZE_SCRIPT + INSTALL_SCRIPT }} />
        <Meta />
        <Links />
      </head>
      <body>
        <ProgressBar />
        <a href="#conteudo" className="sr-only-focusable">
          Pular para o conteúdo
        </a>
        {/* Sidebar (14.5 rem, 232 px at the default text size, from lg up) and the content column, which clips
            horizontally the extended background of the page bar (barra-pagina). Content spans the full column width,
            left-aligned; margins of 12 and 24 px. */}
        <div className="min-h-dvh pr-[env(safe-area-inset-right)] pl-[env(safe-area-inset-left)] lg:grid lg:grid-cols-[14.5rem_minmax(0,1fr)]">
          <Sidebar account={account} />
          <div className="flex min-h-dvh min-w-0 flex-col overflow-x-clip bottom-nav-pad">
            <MobileHeader account={account} />
            {data?.source && hasProblem(data.source) && (
              <div data-menu-inert className="px-3 pt-3 lg:px-6">
                <SourceNotice source={data.source} />
              </div>
            )}
            {/* tabIndex -1: the skip link and the route announcer can focus the content; the scroll margin keeps it
                clear of the sticky mobile header. */}
            <main
              id="conteudo"
              data-menu-inert
              tabIndex={-1}
              className="w-full flex-1 scroll-mt-[calc(3.5rem+env(safe-area-inset-top))] px-3 pt-3 outline-none lg:scroll-mt-0 lg:px-6 lg:pt-6"
            >
              {children}
            </main>
            <Footer updatedAt={data?.updatedAt ?? null} repository={data?.repository ?? null} source={data?.source ?? null} />
          </div>
        </div>
        <BottomNav account={account} />
        <InstallPrompt />
        <RouteAnnouncer />
        <ServiceWorkerRegistrar />
        <ScrollRestoration />
        <Scripts />
      </body>
    </html>
  );
}

export default function App({ loaderData }: Route.ComponentProps) {
  return (
    <>
      <VisitBeacon enabled={loaderData?.visitBeacon ?? false} />
      <Outlet />
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return (
    <>
      <PageMeta title={errorTitle(describeError(error))} index={false} />
      <RouteError error={error} />
    </>
  );
}
