/** Base para download: catálogo dos conjuntos (muda só ao fim das cargas). */
import { getWithCache } from "~/lib/api.server";
import type { DataCatalog } from "~/types/dados";

export function dataCatalog() {
  return getWithCache<DataCatalog>("/api/dados", 300);
}
