/** Downloadable data: catalog of the datasets (changes only when data loads finish). */
import { getWithCache } from "~/lib/api.server";
import type { DataCatalog } from "~/types/data";

/**
 * Catalog of the downloadable datasets (shared, 5 minutes).
 *
 * @endpoint GET /api/dados
 */
export function dataCatalog() {
  return getWithCache<DataCatalog>("/api/dados", 300);
}
