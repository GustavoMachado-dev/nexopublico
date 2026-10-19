import { useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";

let faltaram = false;

/** O root recarrega só se as referências faltaram (API fora no primeiro carregamento). */
export const faltamReferencias = () => faltaram;

/**
 * Referências dos filtros (partidos, UFs, legislaturas, temas...), carregadas uma vez pelo root.
 * Sem elas a página não monta os filtros: o erro vai para o ErrorBoundary da rota.
 */
export function useReferencias() {
  const referencias = useRouteLoaderData<typeof rootLoader>("root")?.referencias;
  faltaram = !referencias;
  if (!referencias) throw new Error("Não foi possível carregar os filtros. Tente de novo em instantes.");
  return referencias;
}
