import { Form, Link } from "react-router";
import type { Route } from "./+types/descadastro";
import { SubmitButton, AccountCard, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { callAccount, requireAccounts, readForm, field } from "~/lib/conta.server";

/*
 * Descadastro dos e-mails de alertas pelo link do próprio e-mail (?u=conta&t=token), sem sessão.
 *
 * GET só mostra o botão: leitores de e-mail e antivírus abrem os links sozinhos, e isso não pode desligar nada.
 * POST desliga. O mesmo endereço atende o descadastro de um clique dos provedores de e-mail (RFC 8058), que
 * enviam POST com List-Unsubscribe=One-Click a partir dos servidores deles: por isso esta action não confere a
 * origem; o token, que só permite desligar os alertas daquela conta, é a autorização.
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
