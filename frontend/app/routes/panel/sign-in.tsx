/**
 * Admin panel sign-in with the panel password.
 *
 * @module ~/routes/panel/sign-in
 * @layer presentation
 * @route /painel/entrar
 */
import { Form, redirect, useSearchParams } from "react-router";
import type { Route } from "./+types/sign-in";
import { PageMeta } from "~/components/sharing";
import { field, readForm } from "~/lib/account.server";
import { panelCookie, requirePanelSameOrigin, requirePanelEnabled, panelSignIn, hasPanelSession, panelReturnTo } from "~/lib/panel.server";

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
  const signIn = panelSignIn(request, field(f, "senha"));
  if (!signIn.ok) return { error: signIn.error };
  const returnTo = panelReturnTo(field(f, "volta"));
  return redirect(returnTo, { headers: { "Set-Cookie": panelCookie(signIn.token) } });
}

export default function PanelSignIn({ actionData }: Route.ComponentProps) {
  const [search] = useSearchParams();

  return (
    <>
      <PageMeta title="Entrar no painel" index={false} />
      <div className="mx-auto mt-6 w-full max-w-sm card p-6">
        <h1 className="text-lg font-semibold">Acesso restrito</h1>
        <p className="mt-1 text-sm muted">Entre com a senha do painel de administração.</p>
        <Form method="post" className="mt-5 flex flex-col gap-4">
          {actionData?.error && (
            <p
              id="painel-senha-erro"
              role="alert"
              className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 dark:bg-red-950/60 dark:text-red-300"
            >
              {actionData.error}
            </p>
          )}
          <input type="hidden" name="volta" value={search.get("volta") ?? ""} />
          <label className="flex flex-col gap-1.5">
            <span className="label">Senha do painel</span>
            <input
              type="password"
              name="senha"
              autoComplete="current-password"
              autoFocus
              required
              aria-invalid={actionData?.error ? true : undefined}
              aria-describedby={actionData?.error ? "painel-senha-erro" : undefined}
              className="field"
            />
          </label>
          <button type="submit" className="btn-primary">
            Entrar
          </button>
        </Form>
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
