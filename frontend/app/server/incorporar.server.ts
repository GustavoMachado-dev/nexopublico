/*
 * Dados dos gráficos incorporados em outros sites. Chamadas compartilhadas (obterComCache): os leitores de uma
 * matéria não gastam a própria cota da API ao ver o gráfico. Parâmetros validados contra a base, porque a chave
 * do cache vem da URL; inválido vira 404.
 */
import { data } from "react-router";
import { getWithCache } from "~/lib/api.server";
import type { DeputySpendingView } from "~/types/deputados";
import type { SpendingOverview } from "~/types/gastos";
import type { VotingEventDetail } from "~/types/votacoes";
import { latestYear, validYear } from "./referencias.server";

const TTL = 600;

function notFound(): never {
  throw data({ title: "Gráfico não encontrado" }, { status: 404 });
}

async function yearFromUrl(value: string | null): Promise<number> {
  const year = await validYear(value, "despesas");
  if (year === false) notFound();
  return year ?? (await latestYear("despesas"));
}

export async function embeddedOverview(search: URLSearchParams) {
  const year = await yearFromUrl(search.get("ano"));
  return getWithCache<SpendingOverview>("/api/gastos", TTL, { ano: year });
}

export async function embeddedDeputySpending(id: string | undefined, search: URLSearchParams) {
  if (!id || !/^[1-9]\d{0,9}$/.test(id)) notFound();
  const year = await yearFromUrl(search.get("ano"));
  return getWithCache<DeputySpendingView>(`/api/deputados/${id}/gastos`, TTL, { ano: year, itens: 1 }).catch(notFound);
}

export async function embeddedVotingEvent(id: string | undefined) {
  if (!id || !/^\d{1,12}-\d{1,4}$/.test(id)) notFound();
  return getWithCache<VotingEventDetail>(`/api/votacoes/${id}`, TTL).catch(notFound);
}
