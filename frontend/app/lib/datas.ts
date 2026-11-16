/**
 * Datas de calendário ("YYYY-MM-DD") sem fuso: as contas são feitas em UTC para o dia não mudar com o
 * fuso do servidor ou do navegador.
 */

const DAY_MS = 86_400_000;

/** Hoje no horário de Brasília, como "YYYY-MM-DD". */
export function todayInBrasilia(now = new Date()): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "America/Sao_Paulo" }).format(now);
}

export function addDays(day: string, days: number): string {
  return new Date(Date.parse(`${day}T00:00:00Z`) + days * DAY_MS).toISOString().slice(0, 10);
}

/** Segunda-feira da semana do dia. */
export function weekStart(day: string): string {
  const week = new Date(`${day}T00:00:00Z`).getUTCDay(); // 0 = domingo
  return addDays(day, week === 0 ? -6 : 1 - week);
}

export function valid(day: string | null | undefined): day is string {
  return !!day && /^\d{4}-\d{2}-\d{2}$/.test(day) && !Number.isNaN(Date.parse(`${day}T00:00:00Z`));
}

const WEEK = ["domingo", "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado"];

/** "2026-10-13" → "terça-feira". */
export function dayOfWeek(day: string): string {
  return WEEK[new Date(`${day}T00:00:00Z`).getUTCDay()];
}

/** Primeiro dia do mês, deslocado `meses` meses (ex.: ("2026-10-17", -1) → "2026-09-01"). */
export function monthStart(day: string, months = 0): string {
  const [a, m] = day.split("-").map(Number);
  return new Date(Date.UTC(a, m - 1 + months, 1)).toISOString().slice(0, 10);
}

/** Mesmo dia `meses` meses depois, limitado ao fim do mês (31/01 + 1 mês → 28 ou 29/02). */
export function addMonths(day: string, months: number): string {
  const [a, m, d] = day.split("-").map(Number);
  const lastItem = new Date(Date.UTC(a, m + months, 0)).getUTCDate();
  return new Date(Date.UTC(a, m - 1 + months, Math.min(d, lastItem))).toISOString().slice(0, 10);
}
