/**
 * Follow and unfollow (the FollowButton on deputy, legislative proposal, topic and voting event pages). POST only.
 * Returns to the originating page; without a session, goes through /entrar and back. An error (nonexistent item,
 * limit) is shown here, with the link back.
 *
 * @module ~/routes/follow
 * @layer presentation
 * @route /seguir
 */
import { Link, redirect } from "react-router";
import type { Route } from "./+types/follow";
import { AccountCard, AccountMessage } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { field, callAccount, requireAccounts, requireSameOrigin, readForm, problemMessage, sessionToken, requestUser, safeReturnTo } from "~/lib/account.server";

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
  return { error: problemMessage(r.problem), returnTo: returnTo };
}

export default function Follow({ actionData }: Route.ComponentProps) {
  return (
    <>
      <PageMeta title="Seguir" index={false} />
      <AccountCard title="Não foi possível seguir">
        <AccountMessage tone="error">{actionData?.error ?? "Tente de novo."}</AccountMessage>
        <div className="mt-4 flex flex-wrap gap-3 text-sm">
          <Link to={actionData?.returnTo ?? "/"} className="link">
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

export { ErrorBoundary } from "~/lib/route";
