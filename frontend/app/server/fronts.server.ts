/**
 * Usecases of the parliamentary fronts domain.
 *
 * @module ~/server/fronts.server
 * @layer application
 */
import type { Caller, QueryParameters } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
import type { ParliamentaryFront, ParliamentaryFrontDetail } from "~/types/fronts";
import type { Page } from "~/types/common";

/**
 * Page of parliamentary fronts.
 *
 * @param caller - The visitor's request.
 * @param parameters - Term, search, sorting and page.
 *
 * @endpoint GET /api/frentes
 */
export function listFronts(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<ParliamentaryFront>>(caller, "/api/frentes", parameters);
}

/**
 * A parliamentary front with its members and composition by party.
 *
 * @param caller - The visitor's request.
 * @param id - Front id.
 *
 * @endpoint GET /api/frentes/{id}
 */
export function fetchFront(caller: Caller, id: number) {
  return backend.get<ParliamentaryFrontDetail>(caller, `/api/frentes/${id}`);
}
