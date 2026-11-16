/** Downloadable data: catalog of the datasets (changes only when data loads finish). */
import { getWithCache } from "~/lib/api.server";
import type { DataCatalog } from "~/types/dados";

export function dataCatalog() {
  return getWithCache<DataCatalog>("/api/dados", 300);
}
