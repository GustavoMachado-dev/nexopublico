import { Form, Link, Outlet } from "react-router";
import type { Route } from "./+types/layout";
import { MetaPagina } from "~/components/compartilhamento";
import { exigirPainelHabilitado, temSessaoPainel } from "~/lib/painel.server";

/** Sem a moldura do site (barra lateral, cabeçalho, rodapé): o painel é uma área isolada. */
export const handle = { moldura: false };

/** Nenhuma página do painel é guardada por cache: são privadas do admin. */
export function headers() {
  return { "Cache-Control": "private, no-store", "X-Robots-Tag": "noindex, nofollow" };
}

export async function loader({ request }: Route.LoaderArgs) {
  exigirPainelHabilitado();
  return { autenticado: temSessaoPainel(request) };
}

export default function PainelLayout({ loaderData }: Route.ComponentProps) {
  return (
    <div className="min-h-dvh bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100">
      <MetaPagina titulo="Painel de administração" indexar={false} />
      <div className="mx-auto flex min-h-dvh max-w-5xl flex-col gap-8 px-4 py-6 sm:px-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <Link to="/painel" className="flex items-center gap-2.5">
            <span className="grid size-8 place-items-center rounded-lg bg-marca-700 text-sm font-bold text-white dark:bg-marca-400 dark:text-slate-950">
              N
            </span>
            <span className="flex flex-col leading-tight">
              <span className="font-semibold">Administração</span>
              <span className="rotulo">NexoPúblico</span>
            </span>
          </Link>
          {loaderData.autenticado && (
            <Form method="post" action="/painel/sair">
              <button type="submit" className="botao">
                Sair
              </button>
            </Form>
          )}
        </header>
        <main className="flex-1">
          <Outlet />
        </main>
        <footer className="border-t border-slate-200 pt-4 text-xs suave dark:border-slate-800">
          Área restrita do administrador. As ações executam cargas de dados no servidor.
        </footer>
      </div>
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
