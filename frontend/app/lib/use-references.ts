import { useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";

let missed = false;

/** The root revalidates only if the references were missing (API down on the first load). */
export const missingReferences = () => missed;

/**
 * Filter references (parties, states, legislative terms, topics...), loaded once by the root.
 * Without them the page cannot build its filters: the error goes to the route's ErrorBoundary.
 */
export function useReferences() {
  const references = useRouteLoaderData<typeof rootLoader>("root")?.referencias;
  missed = !references;
  if (!references) throw new Error("Não foi possível carregar os filtros. Tente de novo em instantes.");
  return references;
}
