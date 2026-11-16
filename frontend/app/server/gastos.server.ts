/** Usecases do domínio gastos: panorama da cota parlamentar e fornecedores. Gastos de um deputado
 * específico são um usecase de deputados — ver server/deputados.server.ts. */
import { get, type Parameters } from "~/lib/api.server";
import type { Supplier, SupplierDetail, SpendingOverview } from "~/types/gastos";
import type { Page } from "~/types/comum";

export function fetchSpendingOverview(request: Request, filters: Parameters) {
  return get<SpendingOverview>(request, "/api/gastos", filters);
}

export function listSuppliers(request: Request, parameters: Parameters) {
  return get<Page<Supplier>>(request, "/api/fornecedores", parameters);
}

export function fetchSupplier(request: Request, id: number, year?: string | null) {
  return get<SupplierDetail>(request, `/api/fornecedores/${id}`, { ano: year });
}
