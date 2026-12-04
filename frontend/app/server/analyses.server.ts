/**
 * Usecases of the analyses domain: proximity map, parliamentary front overlap, proceeding bottlenecks.
 *
 * @module ~/server/analyses.server
 * @layer application
 */
import type { Caller, QueryParameters } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
import type { Bottleneck, OutlierLab, UnusualEntry, ProximityMap, Overlap } from "~/types/analyses";
import type { Page } from "~/types/common";

/**
 * Voting proximity map of a legislative term (the current one by default).
 *
 * @param caller - The visitor's request.
 * @param term - Legislative term from the URL.
 *
 * @endpoint GET /api/analises/proximidade
 */
export function fetchProximityMap(caller: Caller, term?: string | null) {
  return backend.get<ProximityMap>(caller, "/api/analises/proximidade", { legislatura: term });
}

/**
 * Pairs of parliamentary fronts with the most members in common.
 *
 * @param caller - The visitor's request.
 * @param term - Legislative term from the URL.
 * @param limit - Number of pairs.
 *
 * @endpoint GET /api/analises/frentes
 */
export function fetchFrontOverlap(caller: Caller, term?: string | null, limit = 80) {
  return backend.get<Overlap[]>(caller, "/api/analises/frentes", { legislatura: term, limite: limit });
}

/**
 * Time proposals spend in each legislative body, in the year.
 *
 * @param caller - The visitor's request.
 * @param parameters - Year and filters from the URL.
 *
 * @endpoint GET /api/analises/gargalos
 */
export function fetchBottlenecks(caller: Caller, parameters: QueryParameters) {
  return backend.get<Bottleneck[]>(caller, "/api/analises/gargalos", parameters);
}

/**
 * Distribution of each allowance category and the unusual-amount threshold under the chosen criterion.
 *
 * @endpoint GET /api/analises/outliers
 */
export function fetchOutliers(caller: Caller, parameters: QueryParameters) {
  return backend.get<OutlierLab>(caller, "/api/analises/outliers", parameters);
}

/**
 * Expense entries above their own category's threshold, paginated.
 *
 * @endpoint GET /api/analises/outliers/lancamentos
 */
export function listUnusualEntries(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<UnusualEntry>>(caller, "/api/analises/outliers/lancamentos", parameters);
}
