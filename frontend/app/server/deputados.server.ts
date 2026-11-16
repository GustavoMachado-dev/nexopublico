/** Usecases do domínio deputados: tudo sob /api/deputados, incluindo os sub-recursos de um deputado. */
import { get, getWithCache, type Parameters } from "~/lib/api.server";
import type {
  Activity,
  DeputyComparison,
  DeputyListing,
  Distribution,
  DeputySpendingView,
  Mandate,
  Profile,
  SimilarDeputy,
  DeputyVote,
  Authorship,
} from "~/types/deputados";
import type { Page } from "~/types/comum";

export function listDeputies(request: Request, parameters: Parameters) {
  return get<Page<DeputyListing>>(request, "/api/deputados", parameters);
}

export function fetchDeputy(request: Request, id: number, term?: number | null) {
  return get<Profile>(request, `/api/deputados/${id}`, { legislatura: term });
}

/** Muda só nas cargas: compartilhada entre visitantes por alguns minutos. */
export function fetchDistribution(term: number) {
  return getWithCache<Distribution>("/api/deputados/distribuicao", 600, { legislatura: term });
}

/** Não é aguardada por quem chama: a matriz de votos pode demorar na primeira vez, o resultado é streamed. */
export function fetchSimilar(request: Request, id: number, term: number | null, limit: number) {
  return get<SimilarDeputy[]>(request, `/api/deputados/${id}/semelhantes`, { legislatura: term, limite: limit });
}

/** Perfis, concordância de voto e, com `ano`, os gastos por categoria de cada deputado, numa chamada só. */
export function compareDeputies(request: Request, ids: number[], term: string | null, year: number) {
  return get<DeputyComparison>(request, "/api/deputados/comparar", { ids, legislatura: term, ano: year });
}

export function fetchDeputySpending(
  request: Request,
  id: number,
  parameters: { ano?: number | string | null; mes?: string | null; categoria?: string | null; pagina?: string | null; itens: number },
) {
  return get<DeputySpendingView>(request, `/api/deputados/${id}/gastos`, parameters);
}

export function listDeputyVotes(
  request: Request,
  id: number,
  parameters: { ano?: string | null; divergencias?: string | null; pagina?: string | null; itens: number },
) {
  return get<Page<DeputyVote>>(request, `/api/deputados/${id}/votacoes`, parameters);
}

export function listDeputyProposals(
  request: Request,
  id: number,
  parameters: { tipo?: string | null; proponente?: string | null; pagina?: string | null; itens: number },
) {
  return get<Page<Authorship>>(request, `/api/deputados/${id}/proposicoes`, parameters);
}

export function fetchDeputyActivity(request: Request, id: number, term?: number | null) {
  return get<Activity>(request, `/api/deputados/${id}/atuacao`, { legislatura: term });
}

export function fetchDeputyTrajectory(request: Request, id: number) {
  return get<Mandate[]>(request, `/api/deputados/${id}/trajetoria`);
}
