import type { Route } from "./+types/conta-seguimentos";
import { callAccount, requireAccounts, sessionToken, requestUser } from "~/lib/conta.server";
import type { Following } from "~/types/conta";

/**
 * Itens seguidos pela conta da sessão, como "TIPO:alvo", para o BotaoSeguir das páginas que guardam os dados no
 * navegador (clientLoader com cache) e por isso não podem trazer o estado no loader. Sem sessão, chaves null.
 */
export async function loader({ request }: Route.LoaderArgs) {
  requireAccounts();
  const token = sessionToken(request);
  let keys: string[] | null = null;
  if (token && (await requestUser(request))) {
    const r = await callAccount<Following>("/seguimentos", { sessao: token }).catch(() => null);
    if (r?.ok) keys = r.dados.itens.map((i) => `${i.tipo}:${i.alvo}`);
  }
  return Response.json({ chaves: keys }, { headers: { "Cache-Control": "private, no-store" } });
}
