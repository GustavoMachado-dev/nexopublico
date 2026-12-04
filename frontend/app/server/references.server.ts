import { get, getWithCache } from "~/lib/api.server";
import type { Search, References, DataStatus, SourceStatus, Visits, PublicStats } from "~/types/references";

/**
 * Filter values (legislative terms, states, parties, topics...). They rarely change: 10 minutes in memory.
 *
 * @endpoint GET /api/referencias
 */
export function references(term?: number) {
  return getWithCache<References>("/api/referencias", 600, { legislatura: term });
}

/**
 * Data load status: completed loads, totals and key dates (shared, 5 minutes).
 *
 * @endpoint GET /api/sobre/dados
 */
export function dataStatus() {
  return getWithCache<DataStatus>("/api/sobre/dados", 300);
}

/**
 * Whether the Chamber is up and any data load was rejected. Backend checks every 5 minutes: 1 minute in memory.
 *
 * @endpoint GET /api/sobre/fonte
 */
export function sourceStatus() {
  return getWithCache<SourceStatus>("/api/sobre/fonte", 60);
}

/**
 * Visits today, this week, this month, this year and in total. 1 minute in memory.
 *
 * @endpoint GET /api/sobre/visitas
 */
export function visits() {
  return getWithCache<Visits>("/api/sobre/visitas", 60);
}

/**
 * Aggregated public of the accounts (shared, 5 minutes).
 *
 * @endpoint GET /api/sobre/publico
 */
export function publicStats() {
  return getWithCache<PublicStats>("/api/sobre/publico", 300);
}

/** Global search: deputies, proposals, parties, legislative bodies, fronts and suppliers in a single result. */
export function globalSearch(request: Request, q: string, limit: number) {
  return get<Search>(request, "/api/busca", { q, limite: limit });
}

/**
 * Most recent year already loaded for a yearly resource (e.g. `despesas`). Avoids opening an empty page in
 * January, before the year's first data load.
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

/** Years with data for a resource, from most recent to oldest (for the year selectors). */
export async function availableYears(resource: string): Promise<number[]> {
  try {
    const situation = await dataStatus();
    const years = new Set(situation.cargas.filter((c) => c.recurso === resource && c.ano != null).map((c) => c.ano!));
    return [...years].sort((a, b) => b - a);
  } catch {
    return [new Date().getFullYear()];
  }
}

/** Legislative term from the URL, if it exists in the database; undefined without the parameter; false if invalid. */
export async function validTerm(value: string | null): Promise<number | undefined | false> {
  if (value == null || value === "") return undefined;
  const n = Number(value);
  const { legislaturas: terms } = await references();
  return terms.some((l) => l.id === n) ? n : false;
}

/** Year from the URL, if the database has data for it; undefined without the parameter; false if invalid. */
export async function validYear(value: string | null, resource: string): Promise<number | undefined | false> {
  if (value == null || value === "") return undefined;
  const n = Number(value);
  return (await availableYears(resource)).includes(n) ? n : false;
}
