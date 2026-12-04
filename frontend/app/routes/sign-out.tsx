/**
 * Sign out: POST only (a GET link could be triggered by another site). With todas=sim, ends the sessions on every
 * device. The cookie is deleted even if the backend fails.
 *
 * @module ~/routes/sign-out
 * @layer presentation
 * @route /sair
 */
import { redirect } from "react-router";
import type { Route } from "./+types/sign-out";
import { field, readForm, callAccount, clearedSessionCookie, requireAccounts, requireSameOrigin, sessionToken } from "~/lib/account.server";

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
