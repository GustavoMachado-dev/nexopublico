/** Usecases do domínio votações. Votações de um deputado específico são usecase de deputados — ver
 * server/deputados.server.ts. */
import { obter, type Parametros } from "~/lib/api.server";
import type { VotacaoDetalhe, Votacao } from "~/types/votacoes";
import type { Pagina } from "~/types/comum";

export function listarVotacoes(request: Request, parametros: Parametros) {
  return obter<Pagina<Votacao>>(request, "/api/votacoes", parametros);
}

export function buscarVotacao(request: Request, id: string) {
  return obter<VotacaoDetalhe>(request, `/api/votacoes/${encodeURIComponent(id)}`);
}
