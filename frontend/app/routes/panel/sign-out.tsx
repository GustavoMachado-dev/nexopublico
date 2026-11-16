import { redirect } from "react-router";
import type { Route } from "./+types/sign-out";
import { clearedPanelCookie, requirePanelSameOrigin, requirePanelEnabled } from "~/lib/panel.server";

export async function action({ request }: Route.ActionArgs) {
  requirePanelEnabled();
  requirePanelSameOrigin(request);
  return redirect("/painel/entrar", { headers: { "Set-Cookie": clearedPanelCookie() } });
}

/** No GET: only the POST from the Sair button ends the session. */
export async function loader() {
  throw redirect("/painel");
}
