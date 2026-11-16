import { Form, Link } from "react-router";
import type { Route } from "./+types/descadastro";
import { SubmitButton, AccountCard, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { callAccount, requireAccounts, readForm, field } from "~/lib/conta.server";

/*
 * Unsubscribe from alert e-mails through the link in the e-mail itself (?u=conta&t=token), without a session.
 *
 * GET only shows the button: e-mail clients and antivirus software open links on their own, and that must not turn
 * anything off. POST turns alerts off. The same address handles the e-mail providers' one-click unsubscribe (RFC
 * 8058), which send POST with List-Unsubscribe=One-Click from their own servers: that is why this action does not
 * check the origin; the token, which only allows turning off that account's alerts, is the authorization.
 */

function link(url: URL | FormData, name: string) {
  const v = url instanceof URL ? url.searchParams.get(name) : field(url, name);
  return v ?? "";
}

export function loader({ request }: Route.LoaderArgs) {
  requireAccounts();
  const url = new URL(request.url);
  const u = link(url, "u");
  const t = link(url, "t");
  return { u: /^\d{1,18}$/.test(u) ? u : null, t: /^[A-Za-z0-9_-]{10,64}$/.test(t) ? t : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireAccounts();
  const url = new URL(request.url);
  const f = await readForm(request);
  const u = link(f, "u") || link(url, "u");
  const t = link(f, "t") || link(url, "t");
  if (!/^\d{1,18}$/.test(u)) return { ok: false };
  const r = await callAccount("/descadastro", { usuario: Number(u), token: t }).catch(() => null);
  return { ok: r?.ok === true };
}

export default function Unsubscribe({ loaderData, actionData }: Route.ComponentProps) {
  const { u, t } = loaderData;
  return (
    <>
      <PageMeta titulo="Cancelar e-mails de novidades" indexar={false} />
      <AccountCard titulo="Cancelar e-mails de novidades">
        {actionData?.ok ? (
          <AccountMessage tom="aviso">Você não vai mais receber os e-mails de novidades. Os itens seguidos continuam na sua conta.</AccountMessage>
        ) : actionData || !u || !t ? (
          <AccountMessage tom="erro">Link inválido ou incompleto. Altere a preferência em Minha conta.</AccountMessage>
        ) : (
          <Form method="post" className="flex flex-col gap-4">
            <p className="text-sm">Deixar de receber os e-mails de novidades sobre os itens que você segue?</p>
            <input type="hidden" name="u" value={u} />
            <input type="hidden" name="t" value={t} />
            <div>
              <SubmitButton>Cancelar e-mails</SubmitButton>
            </div>
          </Form>
        )}
        <p className="suave mt-4 text-sm">
          <Link to="/conta/seguindo" className="link">
            Itens seguidos e frequência
          </Link>
        </p>
      </AccountCard>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
