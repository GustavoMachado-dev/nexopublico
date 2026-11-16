import { get, getWithCache } from "~/lib/api.server";
import type { Search, References, DataStatus, SourceStatus, Visits, PublicStats } from "~/types/referencias";

/** Valores dos filtros (legislaturas, UFs, partidos, temas...). Mudam pouco: 10 minutos em memória. */
export function references(term?: number) {
  return getWithCache<References>("/api/referencias", 600, { legislatura: term });
}

export function dataStatus() {
  return getWithCache<DataStatus>("/api/sobre/dados", 300);
}

/** Se a Câmara responde e se alguma carga foi recusada. O backend verifica a cada 5 minutos: 1 minuto em memória. */
export function sourceStatus() {
  return getWithCache<SourceStatus>("/api/sobre/fonte", 60);
}

/** Visitas de hoje, da semana, do mês, do ano e total. 1 minuto em memória. */
export function visits() {
  return getWithCache<Visits>("/api/sobre/visitas", 60);
}

export function publicStats() {
  return getWithCache<PublicStats>("/api/sobre/publico", 300);
}

/** Busca global: deputados, proposições, partidos, órgãos, frentes e fornecedores num só resultado. */
export function globalSearch(request: Request, q: string, limit: number) {
  return get<Search>(request, "/api/busca", { q, limite: limit });
}

/**
 * Ano mais recente já carregado de um recurso anual (ex.: despesas). Evita abrir uma página vazia em
 * janeiro, antes da primeira carga do ano.
 */
export async function latestYear(resource: string): Promise<number> {
  const current = new Date().getFullYear();
  try {
    const situation = await dataStatus();
    const years = situation.cargas.filter((c) => c.recurso === resource && c.ano != null).map((c) => c.ano!);
    return years.length ? Math.min(Math.max(...years), current) : current;
  } catch {
    return current;
  }
}

/** Anos com dados de um recurso, do mais recente para o mais antigo (para os seletores de ano). */
export async function availableYears(resource: string): Promise<number[]> {
  try {
    const situation = await dataStatus();
    const years = new Set(situation.cargas.filter((c) => c.recurso === resource && c.ano != null).map((c) => c.ano!));
    return [...years].sort((a, b) => b - a);
  } catch {
    return [new Date().getFullYear()];
  }
}

/** Legislatura da URL, se existe na base; undefined sem parâmetro; false se inválida. */
export async function validTerm(value: string | null): Promise<number | undefined | false> {
  if (value == null || value === "") return undefined;
  const n = Number(value);
  const { legislaturas: terms } = await references();
  return terms.some((l) => l.id === n) ? n : false;
}

/** Ano da URL, se há dados dele na base; undefined sem parâmetro; false se inválido. */
export async function validYear(value: string | null, resource: string): Promise<number | undefined | false> {
  if (value == null || value === "") return undefined;
  const n = Number(value);
  return (await availableYears(resource)).includes(n) ? n : false;
}
