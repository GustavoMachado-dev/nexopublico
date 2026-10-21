/*
 * Dados dos gráficos incorporados em outros sites. Chamadas compartilhadas (obterComCache): os leitores de uma
 * matéria não gastam a própria cota da API ao ver o gráfico. Parâmetros validados contra a base, porque a chave
 * do cache vem da URL; inválido vira 404.
 */
import { data } from "react-router";
import { obterComCache } from "~/lib/api.server";
import type { GastosDeputado } from "~/types/deputados";
import type { PanoramaGastos } from "~/types/gastos";
import type { VotacaoDetalhe } from "~/types/votacoes";
import { anoMaisRecente, anoValido } from "./referencias.server";

const TTL = 600;

function naoEncontrado(): never {
  throw data({ title: "Gráfico não encontrado" }, { status: 404 });
}

async function anoDaUrl(valor: string | null): Promise<number> {
  const ano = await anoValido(valor, "despesas");
  if (ano === false) naoEncontrado();
  return ano ?? (await anoMaisRecente("despesas"));
}

export async function panoramaIncorporado(busca: URLSearchParams) {
  const ano = await anoDaUrl(busca.get("ano"));
  return obterComCache<PanoramaGastos>("/api/gastos", TTL, { ano });
}

export async function gastosDeputadoIncorporado(id: string | undefined, busca: URLSearchParams) {
  if (!id || !/^[1-9]\d{0,9}$/.test(id)) naoEncontrado();
  const ano = await anoDaUrl(busca.get("ano"));
  return obterComCache<GastosDeputado>(`/api/deputados/${id}/gastos`, TTL, { ano, itens: 1 }).catch(naoEncontrado);
}

export async function votacaoIncorporada(id: string | undefined) {
  if (!id || !/^\d{1,12}-\d{1,4}$/.test(id)) naoEncontrado();
  return obterComCache<VotacaoDetalhe>(`/api/votacoes/${id}`, TTL).catch(naoEncontrado);
}
