/** Usecases of the spending domain: overview of the allowance (CEAP) and suppliers. A specific deputy's
 * spending is a deputies usecase — see server/deputies.server.ts. */
import { get, type Parameters } from "~/lib/api.server";
import type { Supplier, SupplierDetail, SpendingOverview } from "~/types/spending";
import type { Page } from "~/types/common";

export function fetchSpendingOverview(request: Request, filters: Parameters) {
  return get<SpendingOverview>(request, "/api/gastos", filters);
}

export function listSuppliers(request: Request, parameters: Parameters) {
  return get<Page<Supplier>>(request, "/api/fornecedores", parameters);
}

export function fetchSupplier(request: Request, id: number, year?: string | null) {
  return get<SupplierDetail>(request, `/api/fornecedores/${id}`, { ano: year });
}
