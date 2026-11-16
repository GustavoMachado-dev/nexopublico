import { useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";

let missed = false;

/** O root recarrega só se as referências faltaram (API fora no primeiro carregamento). */
export const missingReferences = () => missed;

/**
 * Referências dos filtros (partidos, UFs, legislaturas, temas...), carregadas uma vez pelo root.
 * Sem elas a página não monta os filtros: o erro vai para o ErrorBoundary da rota.
 */
export function useReferences() {
  const references = useRouteLoaderData<typeof rootLoader>("root")?.referencias;
  missed = !references;
  if (!references) throw new Error("Não foi possível carregar os filtros. Tente de novo em instantes.");
  return references;
}
