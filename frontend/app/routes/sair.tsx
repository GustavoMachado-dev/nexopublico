import { redirect } from "react-router";
import type { Route } from "./+types/sair";
import { campo, lerFormulario, chamarConta, cookieSessaoApagado, exigirContas, exigirMesmaOrigem, tokenDaSessao } from "~/lib/conta.server";

/*
 * Sair: só POST (um link GET poderia ser disparado por outro site). Com todas=sim, encerra as sessões de todos os
 * aparelhos. O cookie é apagado mesmo se o backend falhar.
 */

export function loader() {
  throw redirect("/conta");
}

export async function action({ request }: Route.ActionArgs) {
  exigirContas();
  exigirMesmaOrigem(request);
  const f = await lerFormulario(request);
  const token = tokenDaSessao(request);
  if (token) await chamarConta("/sair", { sessao: token, todas: campo(f, "todas") === "sim" }).catch(() => null);
  return redirect("/entrar?aviso=saiu", { headers: { "Set-Cookie": cookieSessaoApagado() } });
}

export default function Sair() {
  return null;
}
