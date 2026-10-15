/** Usecases do domínio frentes parlamentares. */
import { obter, type Parametros } from "~/lib/api.server";
import type { Frente, FrenteDetalhe } from "~/types/frentes";
import type { Pagina } from "~/types/comum";

export function listarFrentes(request: Request, parametros: Parametros) {
  return obter<Pagina<Frente>>(request, "/api/frentes", parametros);
}

export function buscarFrente(request: Request, id: number) {
  return obter<FrenteDetalhe>(request, `/api/frentes/${id}`);
}
