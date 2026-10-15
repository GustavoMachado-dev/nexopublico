/** Usecases do domínio órgãos: listagem/detalhe de órgãos e a agenda de eventos. */
import { obter, type Parametros } from "~/lib/api.server";
import type { Evento, Orgao, OrgaoDetalhe } from "~/types/orgaos";
import type { Pagina } from "~/types/comum";

export function listarOrgaos(request: Request, parametros: Parametros) {
  return obter<Pagina<Orgao>>(request, "/api/orgaos", parametros);
}

export function buscarOrgao(request: Request, id: number, ano?: string | null) {
  return obter<OrgaoDetalhe>(request, `/api/orgaos/${id}`, { ano });
}

export function listarEventos(request: Request, parametros: Parametros) {
  return obter<Pagina<Evento>>(request, "/api/eventos", parametros);
}
