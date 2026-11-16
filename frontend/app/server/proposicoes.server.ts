/** Usecases do domínio proposições. Proposições de um deputado específico são usecase de deputados —
 * ver server/deputados.server.ts. */
import { get, getOrAwait, type Parameters } from "~/lib/api.server";
import type { LegislativeProposal, LegislativeProposalDetail } from "~/types/proposicoes";
import type { Page } from "~/types/comum";

export function listProposals(request: Request, parameters: Parameters) {
  return get<Page<LegislativeProposal>>(request, "/api/proposicoes", parameters);
}

/** Se a proposição ainda não está na base, a API a pede à Câmara (202) e a página tenta de novo sozinha. */
export function fetchProposal(request: Request, id: number) {
  return getOrAwait<LegislativeProposalDetail>(request, `/api/proposicoes/${id}`);
}
