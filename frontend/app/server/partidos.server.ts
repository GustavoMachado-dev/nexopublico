/** Usecases of the parties domain. */
import { get } from "~/lib/api.server";
import type { Party, PartyDetail } from "~/types/partidos";

export function listParties(request: Request, term?: string | null) {
  return get<Party[]>(request, "/api/partidos", { legislatura: term });
}

export function fetchParty(request: Request, id: number, term?: string | null) {
  return get<PartyDetail>(request, `/api/partidos/${id}`, { legislatura: term });
}
