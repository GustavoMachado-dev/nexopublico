/** Usecases of the deputies domain: everything under /api/deputados, including a deputy's sub-resources. */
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
} from "~/types/deputies";
import type { Page } from "~/types/common";

export function listDeputies(request: Request, parameters: Parameters) {
  return get<Page<DeputyListing>>(request, "/api/deputados", parameters);
}

export function fetchDeputy(request: Request, id: number, term?: number | null) {
  return get<Profile>(request, `/api/deputados/${id}`, { legislatura: term });
}

/**
 * Changes only with data loads: shared between visitors for a few minutes.
 *
 * @endpoint GET /api/deputados/distribuicao
 */
export function fetchDistribution(term: number) {
  return getWithCache<Distribution>("/api/deputados/distribuicao", 600, { legislatura: term });
}

/** Not awaited by the caller: the vote matrix can be slow the first time, so the result is streamed. */
export function fetchSimilar(request: Request, id: number, term: number | null, limit: number) {
  return get<SimilarDeputy[]>(request, `/api/deputados/${id}/semelhantes`, { legislatura: term, limite: limit });
}

/** Profiles, vote agreement and, with `ano`, each deputy's spending by category, in a single call. */
export function compareDeputies(request: Request, ids: number[], term: string | null, year: number) {
  return get<DeputyComparison>(request, "/api/deputados/comparar", { ids, legislatura: term, ano: year });
}

/**
 * A deputy's allowance expenses: summary, by category, by month and a page of entries.
 *
 * @param caller - The visitor's request.
 * @param id - Deputy id.
 * @param parameters - Year, month, category, page and page size.
 *
 * @endpoint GET /api/deputados/{id}/gastos
 */
export function fetchDeputySpending(
  request: Request,
  id: number,
  parameters: { ano?: number | string | null; mes?: string | null; categoria?: string | null; pagina?: string | null; itens: number },
) {
  return get<DeputySpendingView>(request, `/api/deputados/${id}/gastos`, parameters);
}

/**
 * Page of a deputy's roll-call votes with the party and Government guidance.
 *
 * @param caller - The visitor's request.
 * @param id - Deputy id.
 * @param parameters - Year, divergences only, page and page size.
 *
 * @endpoint GET /api/deputados/{id}/votacoes
 */
export function listDeputyVotes(
  request: Request,
  id: number,
  parameters: { ano?: string | null; divergencias?: string | null; pagina?: string | null; itens: number },
) {
  return get<Page<DeputyVote>>(request, `/api/deputados/${id}/votacoes`, parameters);
}

/**
 * Page of a deputy's authored and co-signed legislative proposals.
 *
 * @param caller - The visitor's request.
 * @param id - Deputy id.
 * @param parameters - Kind, proposer only, page and page size.
 *
 * @endpoint GET /api/deputados/{id}/proposicoes
 */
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
