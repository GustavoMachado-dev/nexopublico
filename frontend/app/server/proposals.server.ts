/**
 * Usecases of the legislative proposals domain. A specific deputy's proposals are a deputies usecase —
 * see server/deputies.server.ts.
 *
 * @module ~/server/proposals.server
 * @layer application
 */
import type { Caller, QueryParameters } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
import type { LegislativeProposal, LegislativeProposalDetail } from "~/types/proposals";
import type { Page } from "~/types/common";

/**
 * Page of legislative proposals matching the search and filters.
 *
 * @param caller - The visitor's request.
 * @param parameters - Text, kind, topic, situation, period, sorting and page.
 *
 * @endpoint GET /api/proposicoes
 */
export function listProposals(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<LegislativeProposal>>(caller, "/api/proposicoes", parameters);
}

/**
 * If the proposal is not stored yet, the API requests it from the Chamber (202) and the page retries by itself.
 *
 * @endpoint GET /api/proposicoes/{id}
 */
export function fetchProposal(caller: Caller, id: number) {
  return backend.getOrAwait<LegislativeProposalDetail>(caller, `/api/proposicoes/${id}`);
}
