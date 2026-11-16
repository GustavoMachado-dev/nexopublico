/** Usecases of the legislative proposals domain. A specific deputy's proposals are a deputies usecase —
 * see server/deputados.server.ts. */
import { get, getOrAwait, type Parameters } from "~/lib/api.server";
import type { LegislativeProposal, LegislativeProposalDetail } from "~/types/proposicoes";
import type { Page } from "~/types/comum";

export function listProposals(request: Request, parameters: Parameters) {
  return get<Page<LegislativeProposal>>(request, "/api/proposicoes", parameters);
}

/** If the proposal is not stored yet, the API requests it from the Chamber (202) and the page retries by itself. */
export function fetchProposal(request: Request, id: number) {
  return getOrAwait<LegislativeProposalDetail>(request, `/api/proposicoes/${id}`);
}
