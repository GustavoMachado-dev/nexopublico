import { resourceName } from "./recursos";

/*
 * Citação de uma página: ABNT (NBR 6023:2018, documento on-line), APA 7 e BibTeX. Autor institucional
 * NexoPúblico, com Gustavo Machado como responsável (decisão D-3 da especificação de circulação).
 *
 * A fonte dos dados é descrita pelos arquivos da Câmara que a página usa (recurso e ano), com a data da carga
 * e o SHA-256 do arquivo. O NexoPúblico guarda só a versão mais recente de cada conjunto: se a Câmara corrigir
 * um dado, a página muda e o hash também.
 */

export const AUTHOR = "NexoPúblico";
export const RESPONSIBLE = { nome: "Gustavo", sobrenome: "Machado" };

/** Uma carga concluída, como /api/sobre/dados a descreve. */
export type DataLoad = {
  recurso: string;
  ano: number | null;
  concluidaEm: string | null;
  cargaId?: number;
  origem?: string | null;
  sha256?: string | null;
};

/** Conjuntos da Câmara usados por grupo de páginas (os "recursos" de controle.carga). */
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
 * Cargas dos recursos pedidos. Recursos anuais: só os anos pedidos, ou todos se `anos` não vier. Cadastros
 * (ano nulo) entram sempre. Ordem: a de `recursos`, depois o ano.
 */
export function selectLoads(loads: readonly DataLoad[], resources: readonly string[], years?: readonly number[]): DataLoad[] {
  const order = new Map(resources.map((r, i) => [r, i]));
  return loads
    .filter((c) => order.has(c.recurso) && (c.ano == null || !years || years.includes(c.ano)))
    .sort((a, b) => order.get(a.recurso)! - order.get(b.recurso)! || (a.ano ?? 0) - (b.ano ?? 0));
}

/**
 * Anos de calendário de uma legislatura (do ano de início ao de fim, ou ao ano corrente se ela não terminou),
 * para escolher os arquivos anuais de uma página por legislatura.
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

export type Citation = {
  titulo: string;
  /** Link permanente (ver lib/link-permanente). */
  link: string;
  /** Data da consulta, AAAA-MM-DD. */
  acessoEm: string;
  cargas: readonly DataLoad[];
};

const ABNT_MONTHS = ["jan.", "fev.", "mar.", "abr.", "maio", "jun.", "jul.", "ago.", "set.", "out.", "nov.", "dez."];
const MONTHS = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];

/** Data AAAA-MM-DD (ou instante ISO) no fuso de Brasília. */
function day(iso: string): string {
  if (/^\d{4}-\d{2}-\d{2}$/.test(iso)) return iso;
  return new Date(iso).toLocaleDateString("sv-SE", { timeZone: "America/Sao_Paulo" });
}

function parts(iso: string) {
  const [a, m, d] = day(iso).split("-").map(Number);
  return { a, m, d };
}

export function abntDate(iso: string): string {
  const { a, m, d } = parts(iso);
  return `${d} ${ABNT_MONTHS[m - 1]} ${a}`;
}

export function longDate(iso: string): string {
  const { a, m, d } = parts(iso);
  return `${d} de ${MONTHS[m - 1]} de ${a}`;
}

/** Intervalo de datas das cargas, em AAAA-MM-DD; null sem cargas datadas. */
function loadsPeriod(loads: readonly DataLoad[]): { inicio: string; fim: string } | null {
  const days = loads.map((c) => c.concluidaEm).filter((c): c is string => !!c).map(day).sort();
  return days.length ? { inicio: days[0], fim: days[days.length - 1] } : null;
}

/** "Despesas da cota 2024–2025; Deputados" — conjuntos e anos, sem repetir o nome de cada arquivo. */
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
    : period.inicio === period.fim
      ? `, carga de ${format(period.fim)}`
      : `, cargas de ${format(period.inicio)} a ${format(period.fim)}`;
  return `Dados da Câmara dos Deputados${datasets ? ` (${datasets})` : ""}${when}`;
}

/** Ano da versão citada: o da carga mais recente, ou o do acesso. */
function versionYear(c: Citation): number {
  return parts(loadsPeriod(c.cargas)?.fim ?? c.acessoEm).a;
}

export function abnt(c: Citation): string {
  return (
    `${AUTHOR.toUpperCase()}. ${c.titulo}. Responsável: ${RESPONSIBLE.nome} ${RESPONSIBLE.sobrenome}. [S. l.], ${versionYear(c)}. ` +
    `${sourceText(c.cargas, abntDate)}. Disponível em: ${c.link}. Acesso em: ${abntDate(c.acessoEm)}.`
  );
}

export function apa(c: Citation): string {
  return `${AUTHOR}. (${versionYear(c)}). ${c.titulo} [${sourceText(c.cargas, longDate)}]. Recuperado em ${longDate(c.acessoEm)}, de ${c.link}`;
}

/** Escapa os caracteres especiais do BibTeX em texto (não em url, que é literal). */
function escapeBibtex(text: string): string {
  return text.replace(/[\\{}%&$#_^~]/g, (ch) =>
    ch === "\\" ? "\\textbackslash{}" : ch === "^" ? "\\^{}" : ch === "~" ? "\\~{}" : `\\${ch}`,
  );
}

/** Chave estável a partir do link: "nexopublico-deputados-220593-legislatura-57". */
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

export function bibtex(c: Citation): string {
  const files = c.cargas
    .filter((k) => k.sha256)
    .map((k) => `${resourceName(k.recurso)}${k.ano != null ? ` ${k.ano}` : ""}: SHA-256 ${k.sha256}`)
    .join("; ");
  const note = `${sourceText(c.cargas, day)}.${files ? ` Arquivos: ${files}.` : ""}`;
  return [
    `@misc{${bibtexKey(c.link)},`,
    `  author = {{${AUTHOR}}},`,
    `  editor = {${RESPONSIBLE.sobrenome}, ${RESPONSIBLE.nome}},`,
    `  title = {{${escapeBibtex(c.titulo)}}},`,
    `  year = {${versionYear(c)}},`,
    `  url = {${c.link}},`,
    `  urldate = {${day(c.acessoEm)}},`,
    `  note = {${escapeBibtex(note)}},`,
    `  language = {portuguese}`,
    `}`,
  ].join("\n");
}
