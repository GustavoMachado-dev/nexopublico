/** Usecases do domínio análises: mapa de proximidade, sobreposição de frentes, gargalos de tramitação. */
import { obter, type Parametros } from "~/lib/api.server";
import type { Gargalo, LaboratorioOutliers, LancamentoIncomum, MapaProximidade, Sobreposicao } from "~/types/analises";
import type { Pagina } from "~/types/comum";

export function buscarMapaProximidade(request: Request, legislatura?: string | null) {
  return obter<MapaProximidade>(request, "/api/analises/proximidade", { legislatura });
}

export function buscarSobreposicaoFrentes(request: Request, legislatura?: string | null, limite = 80) {
  return obter<Sobreposicao[]>(request, "/api/analises/frentes", { legislatura, limite });
}

export function buscarGargalos(request: Request, parametros: Parametros) {
  return obter<Gargalo[]>(request, "/api/analises/gargalos", parametros);
}

/** Distribuição de cada categoria da cota e o limite de valor incomum no critério escolhido. */
export function buscarOutliers(request: Request, parametros: Parametros) {
  return obter<LaboratorioOutliers>(request, "/api/analises/outliers", parametros);
}

/** Lançamentos acima do limite da própria categoria, paginados. */
export function listarLancamentosIncomuns(request: Request, parametros: Parametros) {
  return obter<Pagina<LancamentoIncomum>>(request, "/api/analises/outliers/lancamentos", parametros);
}
