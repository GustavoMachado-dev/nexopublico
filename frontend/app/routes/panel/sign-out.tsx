/**
 * Admin panel sign-out (POST only).
 *
 * @module ~/routes/panel/sign-out
 * @layer presentation
 * @route /painel/sair
 */
import { redirect } from "react-router";
import type { Route } from "./+types/sign-out";
import { clearedPanelCookie, requirePanelSameOrigin, requirePanelEnabled, revokePanelSession } from "~/lib/panel.server";

export async function action({ request }: Route.ActionArgs) {
  requirePanelEnabled();
  requirePanelSameOrigin(request);
  revokePanelSession(request);
  return redirect("/painel/entrar", { headers: { "Set-Cookie": clearedPanelCookie() } });
}

/** No GET: only the POST from the Sair button ends the session. */
export async function loader() {
  throw redirect("/painel");
}
