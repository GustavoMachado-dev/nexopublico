/** Usecases do domínio votações. Votações de um deputado específico são usecase de deputados — ver
 * server/deputados.server.ts. */
import { get, type Parameters } from "~/lib/api.server";
import type { VotingEventDetail, VotingEvent } from "~/types/votacoes";
import type { Page } from "~/types/comum";

export function listVotingEvents(request: Request, parameters: Parameters) {
  return get<Page<VotingEvent>>(request, "/api/votacoes", parameters);
}

export function fetchVotingEvent(request: Request, id: string) {
  return get<VotingEventDetail>(request, `/api/votacoes/${encodeURIComponent(id)}`);
}
