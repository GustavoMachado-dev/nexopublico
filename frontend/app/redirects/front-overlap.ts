/**
 * Old address of the front overlap analysis: a permanent redirect (301) to its current page.
 *
 * @module ~/redirects/front-overlap
 * @layer presentation
 * @route /analises/frentes
 */
import { redirect } from "react-router";
import type { Route } from "./+types/front-overlap";

/**
 * The parliamentary front overlap moved from Análises (/analises/frentes) to Frentes (/frentes/sobreposicao).
 * Permanent redirect, keeping the parameters, so that links already shared and cited keep working and search engines
 * start indexing the new address.
 */
export function loader({ request }: Route.LoaderArgs) {
  return redirect(`/frentes/sobreposicao${new URL(request.url).search}`, 301);
}
