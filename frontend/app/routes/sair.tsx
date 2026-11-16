import { redirect } from "react-router";
import type { Route } from "./+types/sair";
import { field, readForm, callAccount, clearedSessionCookie, requireAccounts, requireSameOrigin, sessionToken } from "~/lib/conta.server";

/*
 * Sair: só POST (um link GET poderia ser disparado por outro site). Com todas=sim, encerra as sessões de todos os
 * aparelhos. O cookie é apagado mesmo se o backend falhar.
 */

export function loader() {
  throw redirect("/conta");
}

export async function action({ request }: Route.ActionArgs) {
  requireAccounts();
  requireSameOrigin(request);
  const f = await readForm(request);
  const token = sessionToken(request);
  if (token) await callAccount("/sair", { sessao: token, todas: field(f, "todas") === "sim" }).catch(() => null);
  return redirect("/entrar?aviso=saiu", { headers: { "Set-Cookie": clearedSessionCookie() } });
}

export default function SignOut() {
  return null;
}
