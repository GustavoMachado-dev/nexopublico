import { redirect } from "react-router";
import type { Route } from "./+types/sair";
import { clearedPanelCookie, requirePanelSameOrigin, requirePanelEnabled } from "~/lib/painel.server";

export async function action({ request }: Route.ActionArgs) {
  requirePanelEnabled();
  requirePanelSameOrigin(request);
  return redirect("/painel/entrar", { headers: { "Set-Cookie": clearedPanelCookie() } });
}

/** Sem GET: só o POST do botão Sair encerra a sessão. */
export async function loader() {
  throw redirect("/painel");
}
