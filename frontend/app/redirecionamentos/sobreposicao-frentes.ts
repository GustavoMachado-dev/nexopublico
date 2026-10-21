import { redirect } from "react-router";
import type { Route } from "./+types/sobreposicao-frentes";

/*
 * A sobreposição entre frentes saiu de Análises (/analises/frentes) para Frentes (/frentes/sobreposicao).
 * Redirecionamento permanente, com os parâmetros, para que links já compartilhados e citados continuem
 * funcionando e os buscadores passem a indexar o endereço novo.
 */
export function loader({ request }: Route.LoaderArgs) {
  return redirect(`/frentes/sobreposicao${new URL(request.url).search}`, 301);
}
