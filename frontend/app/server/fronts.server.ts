/** Usecases of the parliamentary fronts domain. */
import { get, type Parameters } from "~/lib/api.server";
import type { ParliamentaryFront, ParliamentaryFrontDetail } from "~/types/fronts";
import type { Page } from "~/types/common";

export function listFronts(request: Request, parameters: Parameters) {
  return get<Page<ParliamentaryFront>>(request, "/api/frentes", parameters);
}

export function fetchFront(request: Request, id: number) {
  return get<ParliamentaryFrontDetail>(request, `/api/frentes/${id}`);
}
