/** Usecases do domínio gastos: panorama da cota parlamentar e fornecedores. Gastos de um deputado
 * específico são um usecase de deputados — ver server/deputados.server.ts. */
import { obter, type Parametros } from "~/lib/api.server";
import type { Fornecedor, FornecedorDetalhe, PanoramaGastos } from "~/types/gastos";
import type { Pagina } from "~/types/comum";

export function buscarPanoramaGastos(request: Request, filtros: Parametros) {
  return obter<PanoramaGastos>(request, "/api/gastos", filtros);
}

export function listarFornecedores(request: Request, parametros: Parametros) {
  return obter<Pagina<Fornecedor>>(request, "/api/fornecedores", parametros);
}

export function buscarFornecedor(request: Request, id: number, ano?: string | null) {
  return obter<FornecedorDetalhe>(request, `/api/fornecedores/${id}`, { ano });
}
