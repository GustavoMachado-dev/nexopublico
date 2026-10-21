import { nomeRecurso } from "./recursos";

/*
 * Citação de uma página: ABNT (NBR 6023:2018, documento on-line), APA 7 e BibTeX. Autor institucional
 * NexoPúblico, com Gustavo Machado como responsável (decisão D-3 da especificação de circulação).
 *
 * A fonte dos dados é descrita pelos arquivos da Câmara que a página usa (recurso e ano), com a data da carga
 * e o SHA-256 do arquivo. O NexoPúblico guarda só a versão mais recente de cada conjunto: se a Câmara corrigir
 * um dado, a página muda e o hash também.
 */

export const AUTOR = "NexoPúblico";
export const RESPONSAVEL = { nome: "Gustavo", sobrenome: "Machado" };

/** Uma carga concluída, como /api/sobre/dados a descreve. */
export type Carga = {
  recurso: string;
  ano: number | null;
  concluidaEm: string | null;
  cargaId?: number;
  origem?: string | null;
  sha256?: string | null;
};

/** Conjuntos da Câmara usados por grupo de páginas (os "recursos" de controle.carga). */
export const FONTES = {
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
export function selecionarCargas(cargas: readonly Carga[], recursos: readonly string[], anos?: readonly number[]): Carga[] {
  const ordem = new Map(recursos.map((r, i) => [r, i]));
  return cargas
    .filter((c) => ordem.has(c.recurso) && (c.ano == null || !anos || anos.includes(c.ano)))
    .sort((a, b) => ordem.get(a.recurso)! - ordem.get(b.recurso)! || (a.ano ?? 0) - (b.ano ?? 0));
}

/**
 * Anos de calendário de uma legislatura (do ano de início ao de fim, ou ao ano corrente se ela não terminou),
 * para escolher os arquivos anuais de uma página por legislatura.
 */
export function anosDaLegislatura(
  legislaturas: readonly { id: number; inicio: string; fim: string | null }[],
  id: number,
  anoCorrente = new Date().getFullYear(),
): number[] | undefined {
  const l = legislaturas.find((x) => x.id === id);
  if (!l) return undefined;
  const inicio = Number(l.inicio.slice(0, 4));
  const fim = l.fim ? Math.min(Number(l.fim.slice(0, 4)), anoCorrente) : anoCorrente;
  return Array.from({ length: Math.max(0, fim - inicio + 1) }, (_, i) => inicio + i);
}

export type Citacao = {
  titulo: string;
  /** Link permanente (ver lib/link-permanente). */
  link: string;
  /** Data da consulta, AAAA-MM-DD. */
  acessoEm: string;
  cargas: readonly Carga[];
};

const MESES_ABNT = ["jan.", "fev.", "mar.", "abr.", "maio", "jun.", "jul.", "ago.", "set.", "out.", "nov.", "dez."];
const MESES = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];

/** Data AAAA-MM-DD (ou instante ISO) no fuso de Brasília. */
function dia(iso: string): string {
  if (/^\d{4}-\d{2}-\d{2}$/.test(iso)) return iso;
  return new Date(iso).toLocaleDateString("sv-SE", { timeZone: "America/Sao_Paulo" });
}

function partes(iso: string) {
  const [a, m, d] = dia(iso).split("-").map(Number);
  return { a, m, d };
}

export function dataAbnt(iso: string): string {
  const { a, m, d } = partes(iso);
  return `${d} ${MESES_ABNT[m - 1]} ${a}`;
}

export function dataExtenso(iso: string): string {
  const { a, m, d } = partes(iso);
  return `${d} de ${MESES[m - 1]} de ${a}`;
}

/** Intervalo de datas das cargas, em AAAA-MM-DD; null sem cargas datadas. */
function periodoCargas(cargas: readonly Carga[]): { inicio: string; fim: string } | null {
  const dias = cargas.map((c) => c.concluidaEm).filter((c): c is string => !!c).map(dia).sort();
  return dias.length ? { inicio: dias[0], fim: dias[dias.length - 1] } : null;
}

/** "Despesas da cota 2024–2025; Deputados" — conjuntos e anos, sem repetir o nome de cada arquivo. */
export function resumoConjuntos(cargas: readonly Carga[]): string {
  const anos = new Map<string, number[]>();
  for (const c of cargas) {
    const lista = anos.get(c.recurso) ?? [];
    if (c.ano != null) lista.push(c.ano);
    anos.set(c.recurso, lista);
  }
  return [...anos.entries()]
    .map(([recurso, a]) => {
      if (a.length === 0) return nomeRecurso(recurso);
      const min = Math.min(...a);
      const max = Math.max(...a);
      return `${nomeRecurso(recurso)} ${min === max ? min : `${min}–${max}`}`;
    })
    .join("; ");
}

function fonteTexto(cargas: readonly Carga[], formatar: (iso: string) => string): string {
  const periodo = periodoCargas(cargas);
  const conjuntos = resumoConjuntos(cargas);
  const quando = !periodo
    ? ""
    : periodo.inicio === periodo.fim
      ? `, carga de ${formatar(periodo.fim)}`
      : `, cargas de ${formatar(periodo.inicio)} a ${formatar(periodo.fim)}`;
  return `Dados da Câmara dos Deputados${conjuntos ? ` (${conjuntos})` : ""}${quando}`;
}

/** Ano da versão citada: o da carga mais recente, ou o do acesso. */
function anoVersao(c: Citacao): number {
  return partes(periodoCargas(c.cargas)?.fim ?? c.acessoEm).a;
}

export function abnt(c: Citacao): string {
  return (
    `${AUTOR.toUpperCase()}. ${c.titulo}. Responsável: ${RESPONSAVEL.nome} ${RESPONSAVEL.sobrenome}. [S. l.], ${anoVersao(c)}. ` +
    `${fonteTexto(c.cargas, dataAbnt)}. Disponível em: ${c.link}. Acesso em: ${dataAbnt(c.acessoEm)}.`
  );
}

export function apa(c: Citacao): string {
  return `${AUTOR}. (${anoVersao(c)}). ${c.titulo} [${fonteTexto(c.cargas, dataExtenso)}]. Recuperado em ${dataExtenso(c.acessoEm)}, de ${c.link}`;
}

/** Escapa os caracteres especiais do BibTeX em texto (não em url, que é literal). */
function escaparBibtex(texto: string): string {
  return texto.replace(/[\\{}%&$#_^~]/g, (ch) =>
    ch === "\\" ? "\\textbackslash{}" : ch === "^" ? "\\^{}" : ch === "~" ? "\\~{}" : `\\${ch}`,
  );
}

/** Chave estável a partir do link: "nexopublico-deputados-220593-legislatura-57". */
export function chaveBibtex(link: string): string {
  const url = new URL(link);
  const corpo = decodeURIComponent(`${url.pathname}${url.search}`)
    .toLowerCase()
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-|-$/g, "");
  return `nexopublico${corpo ? `-${corpo}` : ""}`;
}

export function bibtex(c: Citacao): string {
  const arquivos = c.cargas
    .filter((k) => k.sha256)
    .map((k) => `${nomeRecurso(k.recurso)}${k.ano != null ? ` ${k.ano}` : ""}: SHA-256 ${k.sha256}`)
    .join("; ");
  const nota = `${fonteTexto(c.cargas, dia)}.${arquivos ? ` Arquivos: ${arquivos}.` : ""}`;
  return [
    `@misc{${chaveBibtex(c.link)},`,
    `  author = {{${AUTOR}}},`,
    `  editor = {${RESPONSAVEL.sobrenome}, ${RESPONSAVEL.nome}},`,
    `  title = {{${escaparBibtex(c.titulo)}}},`,
    `  year = {${anoVersao(c)}},`,
    `  url = {${c.link}},`,
    `  urldate = {${dia(c.acessoEm)}},`,
    `  note = {${escaparBibtex(nota)}},`,
    `  language = {portuguese}`,
    `}`,
  ].join("\n");
}
