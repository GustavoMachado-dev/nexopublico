/**
 * Usecases of the deputies domain: everything under /api/deputados, including a deputy's sub-resources.
 *
 * @module ~/server/deputies.server
 * @layer application
 */
import type { Caller, QueryParameters } from "~/core/ports/backend";
import { backend } from "~/infra/container.server";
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

/**
 * Page of deputies with their metrics.
 *
 * @param caller - The visitor's request.
 * @param parameters - Term, filters, sorting and page.
 *
 * @endpoint GET /api/deputados
 */
export function listDeputies(caller: Caller, parameters: QueryParameters) {
  return backend.get<Page<DeputyListing>>(caller, "/api/deputados", parameters);
}

/**
 * A deputy's profile, metrics and medians of the term.
 *
 * @param caller - The visitor's request.
 * @param id - Deputy id (the Chamber's).
 * @param term - Legislative term.
 *
 * @endpoint GET /api/deputados/{id}
 */
export function fetchDeputy(caller: Caller, id: number, term?: number | null) {
  return backend.get<Profile>(caller, `/api/deputados/${id}`, { legislatura: term });
}

/**
 * Changes only with data loads: shared between visitors for a few minutes.
 *
 * @endpoint GET /api/deputados/distribuicao
 */
export function fetchDistribution(term: number) {
  return backend.getShared<Distribution>("/api/deputados/distribuicao", 600, { legislatura: term });
}

/**
 * Not awaited by the caller: the vote matrix can be slow the first time, so the result is streamed.
 *
 * @endpoint GET /api/deputados/{id}/semelhantes
 */
export function fetchSimilar(caller: Caller, id: number, term: number | null, limit: number) {
  return backend.get<SimilarDeputy[]>(caller, `/api/deputados/${id}/semelhantes`, { legislatura: term, limite: limit });
}

/**
 * Profiles, vote agreement and, with `ano`, each deputy's spending by category, in a single call.
 *
 * @endpoint GET /api/deputados/comparar
 */
export function compareDeputies(caller: Caller, ids: number[], term: string | null, year: number) {
  return backend.get<DeputyComparison>(caller, "/api/deputados/comparar", { ids, legislatura: term, ano: year });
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
  caller: Caller,
  id: number,
  parameters: { ano?: number | string | null; mes?: string | null; categoria?: string | null; pagina?: string | null; itens: number },
) {
  return backend.get<DeputySpendingView>(caller, `/api/deputados/${id}/gastos`, parameters);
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
  caller: Caller,
  id: number,
  parameters: { ano?: string | null; divergencias?: string | null; pagina?: string | null; itens: number },
) {
  return backend.get<Page<DeputyVote>>(caller, `/api/deputados/${id}/votacoes`, parameters);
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
  caller: Caller,
  id: number,
  parameters: { tipo?: string | null; proponente?: string | null; pagina?: string | null; itens: number },
) {
  return backend.get<Page<Authorship>>(caller, `/api/deputados/${id}/proposicoes`, parameters);
}

/**
 * A deputy's legislative bodies, fronts and rapporteurships in the term.
 *
 * @param caller - The visitor's request.
 * @param id - Deputy id.
 * @param term - Legislative term.
 *
 * @endpoint GET /api/deputados/{id}/atuacao
 */
export function fetchDeputyActivity(caller: Caller, id: number, term?: number | null) {
  return backend.get<Activity>(caller, `/api/deputados/${id}/atuacao`, { legislatura: term });
}

/**
 * A deputy's mandates over time.
 *
 * @param caller - The visitor's request.
 * @param id - Deputy id.
 *
 * @endpoint GET /api/deputados/{id}/trajetoria
 */
export function fetchDeputyTrajectory(caller: Caller, id: number) {
  return backend.get<Mandate[]>(caller, `/api/deputados/${id}/trajetoria`);
}
