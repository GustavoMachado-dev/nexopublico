/**
 * Usecases of the parties domain.
 *
 * @module ~/server/parties.server
 * @layer application
 */
import type { Caller } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
import type { Party, PartyDetail } from "~/types/parties";

/**
 * Parties of a legislative term with caucus size, cohesion, alignment and spending.
 *
 * @param caller - The visitor's request.
 * @param term - Legislative term from the URL.
 *
 * @endpoint GET /api/partidos
 */
export function listParties(caller: Caller, term?: string | null) {
  return backend.get<Party[]>(caller, "/api/partidos", { legislatura: term });
}

/**
 * A party with its caucus, metrics, members and migrations.
 *
 * @param caller - The visitor's request.
 * @param id - Party id.
 * @param term - Legislative term from the URL.
 *
 * @endpoint GET /api/partidos/{id}
 */
export function fetchParty(caller: Caller, id: number, term?: string | null) {
  return backend.get<PartyDetail>(caller, `/api/partidos/${id}`, { legislatura: term });
}
