/** Usecases do domínio proposições. Proposições de um deputado específico são usecase de deputados —
 * ver server/deputados.server.ts. */
import { obter, obterOuAguardar, type Parametros } from "~/lib/api.server";
import type { Proposicao, ProposicaoDetalhe } from "~/types/proposicoes";
import type { Pagina } from "~/types/comum";

export function listarProposicoes(request: Request, parametros: Parametros) {
  return obter<Pagina<Proposicao>>(request, "/api/proposicoes", parametros);
}

/** Se a proposição ainda não está na base, a API a pede à Câmara (202) e a página tenta de novo sozinha. */
export function buscarProposicao(request: Request, id: number) {
  return obterOuAguardar<ProposicaoDetalhe>(request, `/api/proposicoes/${id}`);
}
