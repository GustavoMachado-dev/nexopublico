/** Usecases of the legislative bodies domain: body list/detail and the event agenda. */
import { get, type Parameters } from "~/lib/api.server";
import type { LegislativeEvent, LegislativeBody, LegislativeBodyDetail } from "~/types/bodies";
import type { Page } from "~/types/common";

export function listBodies(request: Request, parameters: Parameters) {
  return get<Page<LegislativeBody>>(request, "/api/orgaos", parameters);
}

export function fetchBody(request: Request, id: number, year?: string | null) {
  return get<LegislativeBodyDetail>(request, `/api/orgaos/${id}`, { ano: year });
}

export function listEvents(request: Request, parameters: Parameters) {
  return get<Page<LegislativeEvent>>(request, "/api/eventos", parameters);
}
