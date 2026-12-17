/**
 * Brazilian-style formatting: R$ 1.234,56 · 12.345 · 87,3% · 31/05/2024. Missing values become "—".
 * Everything is deterministic (no browser time zone), so the server HTML and the browser HTML match.
 *
 * @module ~/lib/format
 * @layer shared
 */

const ABSENT = "—";

const fmtCurrency = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const fmtWholeCurrency = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
  maximumFractionDigits: 0,
});
const fmtOneDecimal = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });
const fmtFixedOneDecimal = new Intl.NumberFormat("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const fmtNumber = new Intl.NumberFormat("pt-BR");
const fmtDateTimeBrasilia = new Intl.DateTimeFormat("en-US", {
  timeZone: "America/Sao_Paulo",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
});

type Value = number | null | undefined;

/**
 * Amount in reais with cents (R$ 1.234,56); "—" when missing.
 *
 * @param v - Amount.
 */
export function currency(v: Value): string {
  return v == null ? ABSENT : fmtCurrency.format(v);
}

/** Without cents, for large totals: "R$ 239.270.891". */
export function wholeCurrency(v: Value): string {
  return v == null ? ABSENT : fmtWholeCurrency.format(v);
}

/**
 * For axes and short labels: "R$ 2,3 mi", "R$ 850 mil". Done by hand because Intl's compact notation changes
 * between ICU versions (Node and the browser produced "R$ 2,0 mi" and "R$ 2 mi"), which breaks hydration.
 */
export function compactCurrency(v: Value): string {
  if (v == null) return ABSENT;
  const abs = Math.abs(v);
  const [divisor, suffix] = abs >= 1e9 ? [1e9, " bi"] : abs >= 1e6 ? [1e6, " mi"] : abs >= 1e3 ? [1e3, " mil"] : [1, ""];
  // Always one decimal place for mil, mi and bi ("R$ 486,0 mil"): side-by-side values share the same format.
  return divisor === 1 ? `R$\u00a0${fmtOneDecimal.format(Math.round(v))}` : `R$\u00a0${fmtFixedOneDecimal.format(v / divisor)}${suffix}`;
}

/**
 * Integer with thousands separator (12.345); "—" when missing.
 *
 * @param v - Number.
 */
export function number(v: Value): string {
  return v == null ? ABSENT : fmtNumber.format(v);
}

/** Percentage already on a 0–100 scale (as in the API): 87.25 → "87,3%". */
export function percentage(v: Value, decimals = 1): string {
  if (v == null) return ABSENT;
  return `${v.toLocaleString("pt-BR", { minimumFractionDigits: decimals, maximumFractionDigits: decimals })}%`;
}

/** Fraction from 0 to 1 as a percentage: 0.873 → "87,3%". */
export function fraction(v: Value, decimals = 1): string {
  return v == null ? ABSENT : percentage(v * 100, decimals);
}

/** Index from 0 to 1 with two decimal places: 0.781 → "0,78". */
export function index(v: Value): string {
  return v == null ? ABSENT : v.toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** Number with fixed decimal places, signed when negative: -0.25 → "−0,25". */
export function decimal(v: Value, decimals = 2): string {
  if (v == null) return ABSENT;
  const text = Math.abs(v).toLocaleString("pt-BR", { minimumFractionDigits: decimals, maximumFractionDigits: decimals });
  return v < 0 && Number(text.replace(",", ".")) !== 0 ? `−${text}` : text;
}

/** "2024-05-31" or "2024-05-31T10:00:00" → "31/05/2024", without time zone conversion. */
export function data(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const [a, m, d] = iso.slice(0, 10).split("-");
  return d && m && a ? `${d}/${m}/${a}` : ABSENT;
}

/** "2024-05-31T10:05:00" → "31/05/2024 10:05" (the Chamber's local time, as the API provides it). */
export function dateTime(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const hour = iso.length >= 16 ? iso.slice(11, 16) : "";
  return hour && hour !== "00:00" ? `${data(iso)} ${hour}` : data(iso);
}

/** Instant with a time zone (e.g. "2026-10-12T23:55:44Z") in Brasília time: "12/10/2026 20:55". */
export function instant(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return ABSENT;
  // Built from the parts (not from Intl's text) so it comes out the same on the server and in the browser.
  const p = Object.fromEntries(fmtDateTimeBrasilia.formatToParts(d).map((x) => [x.type, x.value]));
  return `${p.day}/${p.month}/${p.year} ${p.hour}:${p.minute}`;
}

/** Abbreviated month names in Portuguese, January first. */
export const MONTHS = ["jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"];
/** Full month names in Portuguese, January first. */
export const FULL_MONTHS = [
  "janeiro",
  "fevereiro",
  "março",
  "abril",
  "maio",
  "junho",
  "julho",
  "agosto",
  "setembro",
  "outubro",
  "novembro",
  "dezembro",
];

/** "2023-03-01" → "mar/2023". */
export function monthYear(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const [a, m] = iso.split("-");
  return `${MONTHS[Number(m) - 1]}/${a}`;
}

/** CNPJ (14 digits) or CPF (11 digits) with a mask; other values are left as they came. */
export function cnpjCpf(v: string | null | undefined): string {
  if (!v) return ABSENT;
  const d = v.replace(/\D/g, "");
  if (d.length === 14) return d.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, "$1.$2.$3/$4-$5");
  if (d.length === 11) return d.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, "$1.$2.$3-$4");
  return v;
}

/** File size: "6,5 MB", "21 kB". */
export function bytes(n: Value): string {
  if (n == null) return ABSENT;
  if (n < 1000) return `${n} B`;
  const [value, unit] = n < 1e6 ? [n / 1e3, "kB"] : n < 1e9 ? [n / 1e6, "MB"] : [n / 1e9, "GB"];
  return `${value.toLocaleString("pt-BR", { maximumFractionDigits: value < 10 ? 1 : 0 })} ${unit}`;
}

/** Natural person's document (CPF, 11 digits): the page is neither indexed nor given a share preview. */
export function isCpf(v: string | null | undefined): boolean {
  return (v ?? "").replace(/\D/g, "").length === 11;
}

/** "1 votação" / "2 votações". */
export function plural(n: number, singular: string, pluralForm: string): string {
  return `${number(n)} ${n === 1 ? singular : pluralForm}`;
}

/** Years as text: a run of consecutive years as "2008 a 2011", otherwise "2009, 2012 e 2015" (any order in). */
export function yearList(years: number[]): string {
  const sorted = [...years].sort((a, b) => a - b);
  if (sorted.length === 1) return String(sorted[0]);
  if (sorted.every((y, i) => i === 0 || y === sorted[i - 1] + 1)) return `${sorted[0]} a ${sorted[sorted.length - 1]}`;
  return `${sorted.slice(0, -1).join(", ")} e ${sorted[sorted.length - 1]}`;
}

/** Display name when the API does not have the deputy's name (neutral: the sex is unknown here). */
export function deputyName(d: { id: number; nome: string | null }): string {
  return d.nome ?? `Parlamentar ${d.id}`;
}

/**
 * Title of a parliamentarian by the sex the Chamber publishes ("F" or "M"): "Deputada" or "Deputado"; the neutral
 * "Parlamentar" when it is unknown, so that the site never guesses a gender.
 */
export function deputyTitle(sex: string | null | undefined): string {
  if (sex === "F") return "Deputada";
  if (sex === "M") return "Deputado";
  return "Parlamentar";
}

/** "PT-SP", "PT" or "" depending on what is available. */
export function partyState(d: { partido: string | null; uf: string | null }): string {
  return [d.partido, d.uf].filter(Boolean).join("-");
}

/** Chamber categories come in uppercase and sometimes with a trailing period: "COMBUSTÍVEIS E LUBRIFICANTES." */
export function category(name: string): string {
  const clean = name
    .trim()
    .replace(/\.$/, "")
    .replace(/\s*,\s*/g, ", ")
    .toLocaleLowerCase("pt-BR")
    // Acronyms that lowercasing would erase ("passagem aérea - sigepa").
    .replace(/\b(sigepa|rpa)\b/g, (s) => s.toLocaleUpperCase("pt-BR"));
  return clean.charAt(0).toLocaleUpperCase("pt-BR") + clean.slice(1);
}

/** First letter in uppercase, the rest as is: "terça-feira" → "Terça-feira" (CSS `capitalize` would give "Terça-Feira"). */
export function firstUpper(text: string): string {
  return text.charAt(0).toLocaleUpperCase("pt-BR") + text.slice(1);
}

/** Named HTML entities the Chamber's texts use; the numeric ones (&#233; &#xE9;) are decoded by code. */
const ENTITIES: Record<string, string> = {
  nbsp: " ",
  amp: "&",
  lt: "<",
  gt: ">",
  quot: '"',
  apos: "'",
  aacute: "á",
  eacute: "é",
  iacute: "í",
  oacute: "ó",
  uacute: "ú",
  agrave: "à",
  acirc: "â",
  ecirc: "ê",
  ocirc: "ô",
  atilde: "ã",
  otilde: "õ",
  ccedil: "ç",
  uuml: "ü",
  Aacute: "Á",
  Eacute: "É",
  Iacute: "Í",
  Oacute: "Ó",
  Uacute: "Ú",
  Agrave: "À",
  Acirc: "Â",
  Ecirc: "Ê",
  Ocirc: "Ô",
  Atilde: "Ã",
  Otilde: "Õ",
  Ccedil: "Ç",
  Uuml: "Ü",
  ordm: "º",
  ordf: "ª",
  deg: "°",
  sect: "§",
  ndash: "–",
  mdash: "—",
  hellip: "…",
  ldquo: "“",
  rdquo: "”",
  lsquo: "‘",
  rsquo: "’",
  laquo: "«",
  raquo: "»",
  bull: "•",
  middot: "·",
};

/**
 * Text the Chamber publishes as HTML (the description of agenda events: "<p><strong>A - …</strong></p><p></p>…") as
 * plain text, one block per line: paragraphs and <br> become line breaks, list items get a bullet, the other tags go
 * away, entities are decoded, and empty lines are dropped. Text without tags only gets its spaces and lines tidied.
 */
export function htmlToText(html: string): string {
  return html
    .replace(/\r/g, "")
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<li[^>]*>/gi, "\n• ")
    .replace(/<\/(p|div|li|h[1-6]|tr|ul|ol|blockquote)\s*>/gi, "\n")
    .replace(/<[^>]*>/g, "")
    .replace(/&#x([0-9a-f]+);/gi, (s, hex: string) => safeCodePoint(parseInt(hex, 16)) ?? s)
    .replace(/&#(\d+);/g, (s, dec: string) => safeCodePoint(Number(dec)) ?? s)
    .replace(/&([a-z]+);/gi, (s, name: string) => ENTITIES[name] ?? s)
    .split("\n")
    .map((line) => line.replace(/\s+/g, " ").trim())
    .filter(Boolean)
    .join("\n");
}

function safeCodePoint(code: number): string | null {
  return Number.isInteger(code) && code > 0 && code <= 0x10ffff ? String.fromCodePoint(code) : null;
}

/** "Frente Parlamentar Mista em Defesa da Saúde" → "Em Defesa da Saúde" (the prefix repeats on all of them). */
export function frontTitle(title: string): string {
  const short = title.replace(/^Frente Parlamentar( Mista)?( do Congresso Nacional)?\s*/i, "").trim();
  return short ? short.charAt(0).toLocaleUpperCase("pt-BR") + short.slice(1) : title;
}
