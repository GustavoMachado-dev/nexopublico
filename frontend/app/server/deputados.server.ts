/** Usecases do domínio deputados: tudo sob /api/deputados, incluindo os sub-recursos de um deputado. */
import { obter, obterComCache, type Parametros } from "~/lib/api.server";
import type {
  Atuacao,
  ComparacaoDeputados,
  DeputadoListagem,
  Distribuicao,
  GastosDeputado,
  Mandato,
  Perfil,
  Semelhante,
  VotoDeputado,
  Autoria,
} from "~/types/deputados";
import type { Pagina } from "~/types/comum";

export function listarDeputados(request: Request, parametros: Parametros) {
  return obter<Pagina<DeputadoListagem>>(request, "/api/deputados", parametros);
}

export function buscarDeputado(request: Request, id: number, legislatura?: number | null) {
  return obter<Perfil>(request, `/api/deputados/${id}`, { legislatura });
}

/** Muda só nas cargas: compartilhada entre visitantes por alguns minutos. */
export function buscarDistribuicao(legislatura: number) {
  return obterComCache<Distribuicao>("/api/deputados/distribuicao", 600, { legislatura });
}

/** Não é aguardada por quem chama: a matriz de votos pode demorar na primeira vez, o resultado é streamed. */
export function buscarSemelhantes(request: Request, id: number, legislatura: number | null, limite: number) {
  return obter<Semelhante[]>(request, `/api/deputados/${id}/semelhantes`, { legislatura, limite });
}

/** Perfis, concordância de voto e, com `ano`, os gastos por categoria de cada deputado, numa chamada só. */
export function compararDeputados(request: Request, ids: number[], legislatura: string | null, ano: number) {
  return obter<ComparacaoDeputados>(request, "/api/deputados/comparar", { ids, legislatura, ano });
}

export function buscarGastosDeputado(
  request: Request,
  id: number,
  parametros: { ano?: number | string | null; mes?: string | null; categoria?: string | null; pagina?: string | null; itens: number },
) {
  return obter<GastosDeputado>(request, `/api/deputados/${id}/gastos`, parametros);
}

export function listarVotosDeputado(
  request: Request,
  id: number,
  parametros: { ano?: string | null; divergencias?: string | null; pagina?: string | null; itens: number },
) {
  return obter<Pagina<VotoDeputado>>(request, `/api/deputados/${id}/votacoes`, parametros);
}

export function listarProposicoesDeputado(
  request: Request,
  id: number,
  parametros: { tipo?: string | null; proponente?: string | null; pagina?: string | null; itens: number },
) {
  return obter<Pagina<Autoria>>(request, `/api/deputados/${id}/proposicoes`, parametros);
}

export function buscarAtuacaoDeputado(request: Request, id: number, legislatura?: number | null) {
  return obter<Atuacao>(request, `/api/deputados/${id}/atuacao`, { legislatura });
}

export function buscarTrajetoriaDeputado(request: Request, id: number) {
  return obter<Mandato[]>(request, `/api/deputados/${id}/trajetoria`);
}
