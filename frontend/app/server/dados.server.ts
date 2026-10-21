/** Base para download: catálogo dos conjuntos (muda só ao fim das cargas). */
import { obterComCache } from "~/lib/api.server";
import type { CatalogoDados } from "~/types/dados";

export function catalogoDados() {
  return obterComCache<CatalogoDados>("/api/dados", 300);
}
