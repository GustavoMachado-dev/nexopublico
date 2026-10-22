import type { Route } from "./+types/conta-seguimentos";
import { chamarConta, exigirContas, tokenDaSessao, usuarioDaRequisicao } from "~/lib/conta.server";
import type { Seguindo } from "~/types/conta";

/**
 * Itens seguidos pela conta da sessão, como "TIPO:alvo", para o BotaoSeguir das páginas que guardam os dados no
 * navegador (clientLoader com cache) e por isso não podem trazer o estado no loader. Sem sessão, chaves null.
 */
export async function loader({ request }: Route.LoaderArgs) {
  exigirContas();
  const token = tokenDaSessao(request);
  let chaves: string[] | null = null;
  if (token && (await usuarioDaRequisicao(request))) {
    const r = await chamarConta<Seguindo>("/seguimentos", { sessao: token }).catch(() => null);
    if (r?.ok) chaves = r.dados.itens.map((i) => `${i.tipo}:${i.alvo}`);
  }
  return Response.json({ chaves }, { headers: { "Cache-Control": "private, no-store" } });
}
