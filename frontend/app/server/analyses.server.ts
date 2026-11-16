/** Usecases of the analyses domain: proximity map, parliamentary front overlap, proceeding bottlenecks. */
import { get, type Parameters } from "~/lib/api.server";
import type { Bottleneck, OutlierLab, UnusualEntry, ProximityMap, Overlap } from "~/types/analyses";
import type { Page } from "~/types/common";

export function fetchProximityMap(request: Request, term?: string | null) {
  return get<ProximityMap>(request, "/api/analises/proximidade", { legislatura: term });
}

export function fetchFrontOverlap(request: Request, term?: string | null, limit = 80) {
  return get<Overlap[]>(request, "/api/analises/frentes", { legislatura: term, limite: limit });
}

export function fetchBottlenecks(request: Request, parameters: Parameters) {
  return get<Bottleneck[]>(request, "/api/analises/gargalos", parameters);
}

/** Distribution of each allowance category and the unusual-amount threshold under the chosen criterion. */
export function fetchOutliers(request: Request, parameters: Parameters) {
  return get<OutlierLab>(request, "/api/analises/outliers", parameters);
}

/** Expense entries above their own category's threshold, paginated. */
export function listUnusualEntries(request: Request, parameters: Parameters) {
  return get<Page<UnusualEntry>>(request, "/api/analises/outliers/lancamentos", parameters);
}
