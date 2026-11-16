import { Form, redirect, useSearchParams } from "react-router";
import type { Route } from "./+types/entrar";
import { PageMeta } from "~/components/compartilhamento";
import { field, readForm } from "~/lib/conta.server";
import {
  panelCookie,
  createPanelToken,
  requirePanelSameOrigin,
  requirePanelEnabled,
  panelPasswordCorrect,
  hasPanelSession,
  panelReturnTo,
} from "~/lib/painel.server";

export function headers() {
  return { "Cache-Control": "private, no-store", "X-Robots-Tag": "noindex, nofollow" };
}

export async function loader({ request }: Route.LoaderArgs) {
  requirePanelEnabled();
  if (hasPanelSession(request)) throw redirect(panelReturnTo(new URL(request.url).searchParams.get("volta")));
  return null;
}

export async function action({ request }: Route.ActionArgs) {
  requirePanelEnabled();
  requirePanelSameOrigin(request);
  const f = await readForm(request);
  if (!panelPasswordCorrect(field(f, "senha"))) return { erro: "Senha incorreta." };
  const returnTo = panelReturnTo(field(f, "volta"));
  return redirect(returnTo, { headers: { "Set-Cookie": panelCookie(createPanelToken()) } });
}

export default function PanelSignIn({ actionData }: Route.ComponentProps) {
  const [search] = useSearchParams();
  return (
    <>
      <PageMeta titulo="Entrar no painel" indexar={false} />
      <div className="mx-auto mt-6 w-full max-w-sm cartao p-6">
        <h1 className="text-lg font-semibold">Acesso restrito</h1>
        <p className="mt-1 text-sm suave">Entre com a senha do painel de administração.</p>
        <Form method="post" className="mt-5 flex flex-col gap-4">
          {actionData?.erro && (
            <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 dark:bg-red-950/60 dark:text-red-300">
              {actionData.erro}
            </p>
          )}
          <input type="hidden" name="volta" value={search.get("volta") ?? ""} />
          <label className="flex flex-col gap-1.5">
            <span className="rotulo">Senha do painel</span>
            <input type="password" name="senha" autoComplete="current-password" autoFocus required className="campo" />
          </label>
          <button type="submit" className="botao-primario">
            Entrar
          </button>
        </Form>
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
