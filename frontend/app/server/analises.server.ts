/** Usecases do domínio análises: mapa de proximidade, sobreposição de frentes, gargalos de tramitação. */
import { obter, type Parametros } from "~/lib/api.server";
import type { Gargalo, MapaProximidade, Sobreposicao } from "~/types/analises";

export function buscarMapaProximidade(request: Request, legislatura?: string | null) {
  return obter<MapaProximidade>(request, "/api/analises/proximidade", { legislatura });
}

export function buscarSobreposicaoFrentes(request: Request, legislatura?: string | null, limite = 80) {
  return obter<Sobreposicao[]>(request, "/api/analises/frentes", { legislatura, limite });
}

export function buscarGargalos(request: Request, parametros: Parametros) {
  return obter<Gargalo[]>(request, "/api/analises/gargalos", parametros);
}
