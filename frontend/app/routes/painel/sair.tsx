import { redirect } from "react-router";
import type { Route } from "./+types/sair";
import { cookiePainelApagado, exigirMesmaOrigemPainel, exigirPainelHabilitado } from "~/lib/painel.server";

export async function action({ request }: Route.ActionArgs) {
  exigirPainelHabilitado();
  exigirMesmaOrigemPainel(request);
  return redirect("/painel/entrar", { headers: { "Set-Cookie": cookiePainelApagado() } });
}

/** Sem GET: só o POST do botão Sair encerra a sessão. */
export async function loader() {
  throw redirect("/painel");
}
