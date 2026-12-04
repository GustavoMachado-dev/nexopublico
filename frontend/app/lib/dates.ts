/**
 * Calendar dates ("YYYY-MM-DD") without a time zone: arithmetic is done in UTC so the day does not change with
 * the server's or the browser's time zone.
 *
 * @module ~/lib/dates
 * @layer shared
 */

const DAY_MS = 86_400_000;

/** Today in Brasília time, as "YYYY-MM-DD". */
export function todayInBrasilia(now = new Date()): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "America/Sao_Paulo" }).format(now);
}

/**
 * Date plus (or minus) a number of days.
 *
 * @param day - Date (YYYY-MM-DD).
 * @param days - Days to add; negative to subtract.
 */
export function addDays(day: string, days: number): string {
  return new Date(Date.parse(`${day}T00:00:00Z`) + days * DAY_MS).toISOString().slice(0, 10);
}

/** Monday of the day's week. */
export function weekStart(day: string): string {
  // 0 = Sunday
  const week = new Date(`${day}T00:00:00Z`).getUTCDay();
  return addDays(day, week === 0 ? -6 : 1 - week);
}

/**
 * Whether the value is a real calendar date in YYYY-MM-DD form.
 *
 * @param day - Value from the URL or a form.
 */
export function valid(day: string | null | undefined): day is string {
  return !!day && /^\d{4}-\d{2}-\d{2}$/.test(day) && !Number.isNaN(Date.parse(`${day}T00:00:00Z`));
}

const WEEK = ["domingo", "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado"];

/** "2026-10-13" → "terça-feira". */
export function dayOfWeek(day: string): string {
  return WEEK[new Date(`${day}T00:00:00Z`).getUTCDay()];
}

/** First day of the month, shifted by `months` months (e.g. ("2026-10-17", -1) → "2026-09-01"). */
export function monthStart(day: string, months = 0): string {
  const [a, m] = day.split("-").map(Number);
  return new Date(Date.UTC(a, m - 1 + months, 1)).toISOString().slice(0, 10);
}

/** Same day `months` months later, capped at the end of the month (Jan 31 + 1 month → Feb 28 or 29). */
export function addMonths(day: string, months: number): string {
  const [a, m, d] = day.split("-").map(Number);
  const lastItem = new Date(Date.UTC(a, m + months, 0)).getUTCDate();
  return new Date(Date.UTC(a, m - 1 + months, Math.min(d, lastItem))).toISOString().slice(0, 10);
}
