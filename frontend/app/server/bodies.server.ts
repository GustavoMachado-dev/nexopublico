/**
 * Usecases of the legislative bodies domain: body list/detail and the event agenda.
 *
 * @module ~/server/bodies.server
 * @layer application
 */
import type { Caller, QueryParameters } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
import type { LegislativeEvent, LegislativeBody, LegislativeBodyDetail } from "~/types/bodies";
import type { Page } from "~/types/common";

/**
 * Page of legislative bodies matching the filters.
 *
 * @param caller - The visitor's request.
 * @param parameters - Search, kind, status and page.
 *
 * @endpoint GET /api/orgaos
 */
export function listBodies(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<LegislativeBody>>(caller, "/api/orgaos", parameters);
}

/**
 * A legislative body with its members, meetings and stalled proposals.
 *
 * @param caller - The visitor's request.
 * @param id - Body id.
 * @param year - Year of the meetings.
 *
 * @endpoint GET /api/orgaos/{id}
 */
export function fetchBody(caller: Caller, id: number, year?: string | null) {
  return backend.get<LegislativeBodyDetail>(caller, `/api/orgaos/${id}`, { ano: year });
}

/**
 * Page of events of the legislative bodies (the agenda).
 *
 * @param caller - The visitor's request.
 * @param parameters - Period, body, kind and page.
 *
 * @endpoint GET /api/eventos
 */
export function listEvents(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<LegislativeEvent>>(caller, "/api/eventos", parameters);
}
