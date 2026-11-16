/** Usecases do domínio análises: mapa de proximidade, sobreposição de frentes, gargalos de tramitação. */
import { get, type Parameters } from "~/lib/api.server";
import type { Bottleneck, OutlierLab, UnusualEntry, ProximityMap, Overlap } from "~/types/analises";
import type { Page } from "~/types/comum";

export function fetchProximityMap(request: Request, term?: string | null) {
  return get<ProximityMap>(request, "/api/analises/proximidade", { legislatura: term });
}

export function fetchFrontOverlap(request: Request, term?: string | null, limit = 80) {
  return get<Overlap[]>(request, "/api/analises/frentes", { legislatura: term, limite: limit });
}

export function fetchBottlenecks(request: Request, parameters: Parameters) {
  return get<Bottleneck[]>(request, "/api/analises/gargalos", parameters);
}

/** Distribuição de cada categoria da cota e o limite de valor incomum no critério escolhido. */
export function fetchOutliers(request: Request, parameters: Parameters) {
  return get<OutlierLab>(request, "/api/analises/outliers", parameters);
}

/** Lançamentos acima do limite da própria categoria, paginados. */
export function listUnusualEntries(request: Request, parameters: Parameters) {
  return get<Page<UnusualEntry>>(request, "/api/analises/outliers/lancamentos", parameters);
}
