/**
 * Usecases of the voting events domain. A specific deputy's voting events are a deputies usecase — see
 * server/deputies.server.ts.
 *
 * @module ~/server/voting.server
 * @layer application
 */
import type { Caller, QueryParameters } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
import type { VotingEventDetail, VotingEvent } from "~/types/voting";
import type { Page } from "~/types/common";

/**
 * Page of voting events matching the filters.
 *
 * @param caller - The visitor's request.
 * @param parameters - Period, body, result, kind and page.
 *
 * @endpoint GET /api/votacoes
 */
export function listVotingEvents(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<VotingEvent>>(caller, "/api/votacoes", parameters);
}

/**
 * A voting event with its result, party guidance and individual votes.
 *
 * @param caller - The visitor's request.
 * @param id - Voting event id ("2589598-15").
 *
 * @endpoint GET /api/votacoes/{id}
 */
export function fetchVotingEvent(caller: Caller, id: string) {
  return backend.get<VotingEventDetail>(caller, `/api/votacoes/${encodeURIComponent(id)}`);
}
