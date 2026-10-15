/** Usecases do domínio partidos. */
import { obter } from "~/lib/api.server";
import type { Partido, PartidoDetalhe } from "~/types/partidos";

export function listarPartidos(request: Request, legislatura?: string | null) {
  return obter<Partido[]>(request, "/api/partidos", { legislatura });
}

export function buscarPartido(request: Request, id: number, legislatura?: string | null) {
  return obter<PartidoDetalhe>(request, `/api/partidos/${id}`, { legislatura });
}
