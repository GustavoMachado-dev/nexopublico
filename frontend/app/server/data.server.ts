/**
 * Downloadable data: catalog of the datasets (changes only when data loads finish).
 *
 * @module ~/server/data.server
 * @layer application
 */
import { backend } from "~/infra/container.server";
import type { DataCatalog } from "~/types/data";

/**
 * Catalog of the downloadable datasets (shared, 5 minutes).
 *
 * @endpoint GET /api/dados
 */
export function dataCatalog() {
  return backend.getShared<DataCatalog>("/api/dados", 300);
}
