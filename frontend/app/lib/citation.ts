/**
 * Citation of a page: ABNT (NBR 6023:2018, online document), APA 7 and BibTeX. Institutional author
 * NexoPúblico, with Gustavo Machado as the person responsible (decision D-3 of the circulation spec).
 *
 * The data source is described by the Chamber files the page uses (resource and year), with the data load date
 * and the file's SHA-256. NexoPúblico keeps only the most recent version of each dataset: if the Chamber
 * corrects a value, the page changes and so does the hash.
 *
 * @module ~/lib/citation
 * @layer shared
 */
import { resourceName } from "./resources";

/** Institutional author of the citations. */
export const AUTHOR = "NexoPúblico";
/** Person responsible for the platform, cited as the dataset's organizer. */
export const RESPONSIBLE = { name: "Gustavo", surname: "Machado" };

/** A completed data load, as /api/sobre/dados describes it. */
export type DataLoad = {
  recurso: string;
  ano: number | null;
  concluidaEm: string | null;
  cargaId?: number;
  origem?: string | null;
  sha256?: string | null;
};

/**
 * When the most recent completed data load finished (ISO instant), or null when none has: the site's "data updated
 * on" date, in the footer, on /sobre, in citations and in the share images' footer and cache key.
 */
export function latestLoad(loads: readonly Pick<DataLoad, "concluidaEm">[]): string | null {
  return loads.reduce<string | null>((latest, c) => (c.concluidaEm && (!latest || c.concluidaEm > latest) ? c.concluidaEm : latest), null);
}

/** Chamber datasets used by each group of pages (the `recurso` values of `controle.carga`). */
export const SOURCES = {
  deputados: ["deputados", "deputados_historico"],
  despesas: ["despesas"],
  votacoes: ["votacoes", "votacoes_votos", "votacoes_orientacoes", "votacoes_objetos", "votacoes_proposicoes"],
  proposicoes: ["proposicoes", "proposicoes_autores", "proposicoes_temas", "proposicoes_tramitacoes"],
  orgaos: ["orgaos", "orgaos_deputados"],
  eventos: ["eventos", "eventos_orgaos", "eventos_presenca"],
  frentes: ["frentes", "frentes_deputados"],
  partidos: ["partidos"],
} as const;

/**
 * Data loads of the requested resources. Yearly resources: only the requested years, or all of them if `years`
 * is omitted. Reference data (null year) is always included. Order: that of `resources`, then the year.
 */
export function selectLoads(loads: readonly DataLoad[], resources: readonly string[], years?: readonly number[]): DataLoad[] {
  const order = new Map(resources.map((r, i) => [r, i]));
  return loads
    .filter((c) => order.has(c.recurso) && (c.ano == null || !years || years.includes(c.ano)))
    .sort((a, b) => order.get(a.recurso)! - order.get(b.recurso)! || (a.ano ?? 0) - (b.ano ?? 0));
}

/**
 * Calendar years of a legislative term (from the start year to the end year, or to the current year if it has not
 * ended), to choose the yearly files for a page organized by legislative term.
 */
export function termYears(
  terms: readonly { id: number; inicio: string; fim: string | null }[],
  id: number,
  currentYear = new Date().getFullYear(),
): number[] | undefined {
  const l = terms.find((x) => x.id === id);
  if (!l) return undefined;
  const start = Number(l.inicio.slice(0, 4));
  const end = l.fim ? Math.min(Number(l.fim.slice(0, 4)), currentYear) : currentYear;
  return Array.from({ length: Math.max(0, end - start + 1) }, (_, i) => start + i);
}

/** What a citation needs: title, permanent link, access date and the data loads behind the page. */
export type Citation = {
  title: string;
  /** Permalink (see lib/permalink). */
  link: string;
  /** Access date, YYYY-MM-DD. */
  accessedAt: string;
  loads: readonly DataLoad[];
};

const ABNT_MONTHS = ["jan.", "fev.", "mar.", "abr.", "maio", "jun.", "jul.", "ago.", "set.", "out.", "nov.", "dez."];
const MONTHS = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];

/** Date YYYY-MM-DD (or ISO instant) in the Brasília time zone. */
function day(iso: string): string {
  if (/^\d{4}-\d{2}-\d{2}$/.test(iso)) return iso;
  return new Date(iso).toLocaleDateString("sv-SE", { timeZone: "America/Sao_Paulo" });
}

function parts(iso: string) {
  const [a, m, d] = day(iso).split("-").map(Number);
  return { a, m, d };
}

/**
 * Access date in ABNT format ("21 out. 2026").
 *
 * @param iso - Date (YYYY-MM-DD).
 */
export function abntDate(iso: string): string {
  const { a, m, d } = parts(iso);
  return `${d} ${ABNT_MONTHS[m - 1]} ${a}`;
}

/**
 * Date in full Portuguese ("21 de outubro de 2026").
 *
 * @param iso - Date (YYYY-MM-DD).
 */
export function longDate(iso: string): string {
  const { a, m, d } = parts(iso);
  return `${d} de ${MONTHS[m - 1]} de ${a}`;
}

/** Date range of the data loads, as YYYY-MM-DD; null without dated loads. */
function loadsPeriod(loads: readonly DataLoad[]): { start: string; end: string } | null {
  const end = latestLoad(loads);
  if (!end) return null;
  const start = loads.reduce((earliest, c) => (c.concluidaEm && c.concluidaEm < earliest ? c.concluidaEm : earliest), end);
  return { start: day(start), end: day(end) };
}

/** "Despesas da cota 2024–2025; Deputados" — datasets and years, without repeating each file's name. */
export function datasetsSummary(loads: readonly DataLoad[]): string {
  const years = new Map<string, number[]>();
  for (const c of loads) {
    const items = years.get(c.recurso) ?? [];
    if (c.ano != null) items.push(c.ano);
    years.set(c.recurso, items);
  }
  return [...years.entries()]
    .map(([resource, a]) => {
      if (a.length === 0) return resourceName(resource);
      const min = Math.min(...a);
      const max = Math.max(...a);
      return `${resourceName(resource)} ${min === max ? min : `${min}–${max}`}`;
    })
    .join("; ");
}

function sourceText(loads: readonly DataLoad[], format: (iso: string) => string): string {
  const period = loadsPeriod(loads);
  const datasets = datasetsSummary(loads);
  const when = !period
    ? ""
    : period.start === period.end
      ? `, carga de ${format(period.end)}`
      : `, cargas de ${format(period.start)} a ${format(period.end)}`;
  return `Dados da Câmara dos Deputados${datasets ? ` (${datasets})` : ""}${when}`;
}

/** Year of the cited version: that of the most recent data load, or of the access. */
function versionYear(c: Citation): number {
  return parts(loadsPeriod(c.loads)?.end ?? c.accessedAt).a;
}

/**
 * Citation in ABNT NBR 6023:2018 (online document).
 *
 * @param c - What to cite.
 */
export function abnt(c: Citation): string {
  return (
    `${AUTHOR.toUpperCase()}. ${c.title}. Responsável: ${RESPONSIBLE.name} ${RESPONSIBLE.surname}. [S. l.], ${versionYear(c)}. ` +
    `${sourceText(c.loads, abntDate)}. Disponível em: ${c.link}. Acesso em: ${abntDate(c.accessedAt)}.`
  );
}

/**
 * Citation in APA 7.
 *
 * @param c - What to cite.
 */
export function apa(c: Citation): string {
  return `${AUTHOR}. (${versionYear(c)}). ${c.title} [${sourceText(c.loads, longDate)}]. Recuperado em ${longDate(c.accessedAt)}, de ${c.link}`;
}

/** Escapes BibTeX special characters in text (not in url, which is literal). */
function escapeBibtex(text: string): string {
  return text.replace(/[\\{}%&$#_^~]/g, (ch) => (ch === "\\" ? "\\textbackslash{}" : ch === "^" ? "\\^{}" : ch === "~" ? "\\~{}" : `\\${ch}`));
}

/** Stable key derived from the link: "nexopublico-deputados-220593-legislatura-57". */
export function bibtexKey(link: string): string {
  const url = new URL(link);
  const body = decodeURIComponent(`${url.pathname}${url.search}`)
    .toLowerCase()
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-|-$/g, "");
  return `nexopublico${body ? `-${body}` : ""}`;
}

/**
 * BibTeX entry (@misc) of the page.
 *
 * @param c - What to cite.
 */
export function bibtex(c: Citation): string {
  const files = c.loads
    .filter((k) => k.sha256)
    .map((k) => `${resourceName(k.recurso)}${k.ano != null ? ` ${k.ano}` : ""}: SHA-256 ${k.sha256}`)
    .join("; ");
  const note = `${sourceText(c.loads, day)}.${files ? ` Arquivos: ${files}.` : ""}`;
  return [
    `@misc{${bibtexKey(c.link)},`,
    `  author = {{${AUTHOR}}},`,
    `  editor = {${RESPONSIBLE.surname}, ${RESPONSIBLE.name}},`,
    `  title = {{${escapeBibtex(c.title)}}},`,
    `  year = {${versionYear(c)}},`,
    `  url = {${c.link}},`,
    `  urldate = {${day(c.accessedAt)}},`,
    `  note = {${escapeBibtex(note)}},`,
    `  language = {portuguese}`,
    `}`,
  ].join("\n");
}
