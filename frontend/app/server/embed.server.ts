/**
 * Data for charts embedded in other sites. Shared calls (backend.getShared): readers of an article do not spend their
 * own API quota when viewing the chart. QueryParameters are validated against the database, because the cache key
 * comes from the URL; anything invalid becomes a 404.
 *
 * @module ~/server/embed.server
 * @layer application
 */
import { data } from "react-router";
import { backend } from "~/infra/container.server";
import type { DeputySpendingView } from "~/types/deputies";
import type { SpendingOverview } from "~/types/spending";
import type { VotingEventDetail } from "~/types/voting";
import { latestYear, validYear } from "./references.server";

const TTL = 600;

function notFound(): never {
  throw data({ title: "Gráfico não encontrado" }, { status: 404 });
}

async function yearFromUrl(value: string | null): Promise<number> {
  const year = await validYear(value, "despesas");
  if (year === false) notFound();
  return year ?? (await latestYear("despesas"));
}

/**
 * Monthly allowance spending of the year in the URL, for the embedded chart.
 *
 * @param search - The embed URL's parameters.
 * @throws A 404 route error for a year without data.
 *
 * @endpoint GET /api/gastos
 */
export async function embeddedOverview(search: URLSearchParams) {
  const year = await yearFromUrl(search.get("ano"));
  return backend.getShared<SpendingOverview>("/api/gastos", TTL, { ano: year });
}

/**
 * A deputy's monthly allowance spending, for the embedded chart.
 *
 * @param id - Deputy id from the URL.
 * @param search - The embed URL's parameters.
 * @throws A 404 route error for an invalid id or year.
 *
 * @endpoint GET /api/deputados/{id}/gastos
 */
export async function embeddedDeputySpending(id: string | undefined, search: URLSearchParams) {
  if (!id || !/^[1-9]\d{0,9}$/.test(id)) notFound();
  const year = await yearFromUrl(search.get("ano"));
  return backend.getShared<DeputySpendingView>(`/api/deputados/${id}/gastos`, TTL, { ano: year, itens: 1 }).catch(notFound);
}

/**
 * A voting event's scoreboard, for the embedded chart.
 *
 * @param id - Voting event id from the URL.
 * @throws A 404 route error for an invalid or unknown id.
 *
 * @endpoint GET /api/votacoes/{id}
 */
export async function embeddedVotingEvent(id: string | undefined) {
  if (!id || !/^\d{1,12}-\d{1,4}$/.test(id)) notFound();
  return backend.getShared<VotingEventDetail>(`/api/votacoes/${id}`, TTL).catch(notFound);
}
