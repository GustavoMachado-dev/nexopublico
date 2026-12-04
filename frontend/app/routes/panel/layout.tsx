/**
 * Admin panel frame: isolated from the site (own cookie, noindex, no cache) and enabled only by configuration.
 *
 * @module ~/routes/panel/layout
 * @layer presentation
 * @route /painel
 */
import { Form, Link, Outlet } from "react-router";
import type { Route } from "./+types/layout";
import { PageMeta } from "~/components/sharing";
import { requirePanelEnabled, hasPanelSession } from "~/lib/panel.server";

/** Without the site frame (sidebar, header, footer): the admin panel is an isolated area. */
export const handle = { frame: false };

/** No admin panel page is cached: they are private to the admin. */
export function headers() {
  return { "Cache-Control": "private, no-store", "X-Robots-Tag": "noindex, nofollow" };
}

export async function loader({ request }: Route.LoaderArgs) {
  requirePanelEnabled();
  return { authenticated: hasPanelSession(request) };
}

export default function PanelLayout({ loaderData }: Route.ComponentProps) {
  return (
    <div className="min-h-dvh bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
      <PageMeta title="Painel de administração" index={false} />
      <div className="mx-auto flex min-h-dvh max-w-5xl flex-col gap-8 px-4 py-6 sm:px-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <Link to="/painel" className="flex items-center gap-2.5">
            <span className="grid size-8 place-items-center rounded-lg bg-brand-700 text-sm font-bold text-white dark:bg-brand-400 dark:text-slate-950">
              N
            </span>
            <span className="flex flex-col leading-tight">
              <span className="font-semibold">Administração</span>
              <span className="label">NexoPúblico</span>
            </span>
          </Link>
          {loaderData.authenticated && (
            <Form method="post" action="/painel/sair">
              <button type="submit" className="btn">
                Sair
              </button>
            </Form>
          )}
        </header>
        <main className="flex-1">
          <Outlet />
        </main>
        <footer className="border-t border-slate-200 pt-4 text-xs muted dark:border-slate-800">
          Área restrita do administrador. As ações executam cargas de dados no servidor.
        </footer>
      </div>
    </div>
  );
}

export { ErrorBoundary } from "~/lib/route";
