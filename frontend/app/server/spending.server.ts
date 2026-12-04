/**
 * Usecases of the spending domain: overview of the allowance (CEAP) and suppliers. A specific deputy's
 * spending is a deputies usecase — see server/deputies.server.ts.
 *
 * @module ~/server/spending.server
 * @layer application
 */
import type { Caller, QueryParameters } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
import type { Supplier, SupplierDetail, SpendingOverview } from "~/types/spending";
import type { Page } from "~/types/common";

/**
 * Allowance spending overview: totals, monthly series, categories, parties, states and top suppliers.
 *
 * @param caller - The visitor's request.
 * @param filters - Year, month, party, state and category.
 *
 * @endpoint GET /api/gastos
 */
export function fetchSpendingOverview(caller: Caller, filters: QueryParameters) {
  return backend.get<SpendingOverview>(caller, "/api/gastos", filters);
}

/**
 * Page of allowance suppliers by amount received.
 *
 * @param caller - The visitor's request.
 * @param parameters - Year, search, category and page.
 *
 * @endpoint GET /api/fornecedores
 */
export function listSuppliers(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<Supplier>>(caller, "/api/fornecedores", parameters);
}

/**
 * A supplier with the amounts received by deputy, category and month.
 *
 * @param caller - The visitor's request.
 * @param id - Supplier id.
 * @param year - Year from the URL.
 *
 * @endpoint GET /api/fornecedores/{id}
 */
export function fetchSupplier(caller: Caller, id: number, year?: string | null) {
  return backend.get<SupplierDetail>(caller, `/api/fornecedores/${id}`, { ano: year });
}
