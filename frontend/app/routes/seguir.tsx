import { Link, redirect } from "react-router";
import type { Route } from "./+types/seguir";
import { AccountCard, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { field, callAccount, requireAccounts, requireSameOrigin, readForm, problemMessage, sessionToken, requestUser, safeReturnTo } from "~/lib/conta.server";

/*
 * Follow and unfollow (the FollowButton on deputy, legislative proposal, topic and voting event pages). POST only.
 * Returns to the originating page; without a session, goes through /entrar and back. An error (nonexistent item,
 * limit) is shown here, with the link back.
 */

export function loader() {
  throw redirect("/conta/seguindo");
}

export async function action({ request }: Route.ActionArgs) {
  requireAccounts();
  requireSameOrigin(request);
  const f = await readForm(request);
  const returnTo = safeReturnTo(field(f, "volta"));
  const token = sessionToken(request);
  if (!token || !(await requestUser(request))) throw redirect(`/entrar?volta=${encodeURIComponent(returnTo)}`);
  const path = field(f, "acao") === "deixar" ? "/deixar-de-seguir" : "/seguir";
  const r = await callAccount(path, { sessao: token, tipo: field(f, "tipo"), alvo: field(f, "alvo") });
  if (r.ok) throw redirect(returnTo);
  return { erro: problemMessage(r.problema), volta: returnTo };
}

export default function Follow({ actionData }: Route.ComponentProps) {
  return (
    <>
      <PageMeta titulo="Seguir" indexar={false} />
      <AccountCard titulo="Não foi possível seguir">
        <AccountMessage tom="erro">{actionData?.erro ?? "Tente de novo."}</AccountMessage>
        <div className="mt-4 flex flex-wrap gap-3 text-sm">
          <Link to={actionData?.volta ?? "/"} className="link">
            Voltar
          </Link>
          <Link to="/conta/seguindo" className="link">
            Itens seguidos
          </Link>
        </div>
      </AccountCard>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
