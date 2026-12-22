/**
 * Content of the share previews (Open Graph image, description and alt text) for each kind of page. The same
 * facts as the page, with unit, period and the median as a reference when available; no text passes judgment.
 * Pure functions: the image is assembled in lib/image.server.tsx.
 *
 * @module ~/lib/sharing
 * @layer shared
 */
import { data, currency, number, percentage } from "./format";
import type { Profile } from "~/types/deputies";
import type { SupplierDetail } from "~/types/spending";
import type { ParliamentaryFrontDetail } from "~/types/fronts";
import type { LegislativeBodyDetail } from "~/types/bodies";
import type { PartyDetail } from "~/types/parties";
import type { LegislativeProposalDetail } from "~/types/proposals";
import type { VotingEventDetail } from "~/types/voting";

/**
 * Layout version of the preview images, carried in their file name (`204554-v2.png`). Raise it when the image
 * template changes: platforms such as LinkedIn keep an image by its URL, so only a new name makes them fetch it again.
 */
export const PREVIEW_LAYOUT = 2;

/** File name of an item's preview image in the current layout. */
export const previewFile = (id: string | number) => `${id}-v${PREVIEW_LAYOUT}.png`;

/** Labeled value in a preview image ("Gasto em 2024: R$ …"), with an optional reference. */
export type PreviewLine = { label: string; value: string; reference?: string };

/** Content of a preview image: overline, title, text and labeled values. */
export type Preview = {
  /** Line above the title, beside the logo: page kind and period; empty on section pages. */
  overline: string;
  title: string;
  /** Optional paragraph (summary/ementa, section description). */
  text?: string;
  rows: PreviewLine[];
};

/** Truncates at the limit, on a word boundary, with an ellipsis. */
export function truncate(text: string, max: number): string {
  const clean = text.replace(/\s+/g, " ").trim();
  if (clean.length <= max) return clean;
  const cutoff = clean.slice(0, max - 1);
  const space = cutoff.lastIndexOf(" ");
  return `${(space > max * 0.6 ? cutoff.slice(0, space) : cutoff).replace(/[\s,;:.–—-]+$/, "")}…`;
}

/** Image alt text: the same information as sentences. */
export function altText(p: Preview): string {
  const rows = p.rows.map((l) => `${l.label}: ${l.value}${l.reference ? ` (${l.reference})` : ""}`);
  return [p.overline, p.title, p.text, ...rows].filter(Boolean).join(". ") + ".";
}

/** Short description (meta description, og:description), up to 160 characters. */
export function previewDescription(p: Preview): string {
  const rows = p.rows.map((l) => `${l.label}: ${l.value}${l.reference ? ` (${l.reference})` : ""}`);
  return truncate([p.text, ...rows].filter(Boolean).join("; ") || p.overline, 160);
}

const term = (n: number) => `${n}ª legislatura`;

/**
 * Preview of a deputy page.
 *
 * @param p - The deputy's profile.
 */
export function deputyPreview(p: Profile): Preview {
  const m = p.metricas;
  const median = p.comparacao.camara;
  const partyState = [p.mandatoAtual?.partido, p.mandatoAtual?.uf].filter(Boolean).join("-");
  const rows: PreviewLine[] = [
    { label: "Gasto da cota na legislatura", value: currency(m.gasto), reference: `mediana da Câmara: ${currency(median.gasto)}` },
  ];
  if (m.presencaVotacoes.percentual != null) {
    rows.push({
      label: "Presença em votações nominais do Plenário",
      value: `${percentage(m.presencaVotacoes.percentual)} (${number(m.presencaVotacoes.parte)} de ${number(m.presencaVotacoes.total)})`,
      reference: `mediana: ${percentage(median.presencaVotacoes)}`,
    });
  }
  return {
    overline: ["Câmara dos Deputados", partyState, term(p.legislatura)].filter(Boolean).join(" · "),
    title: p.nome,
    rows,
  };
}

/**
 * Preview of a voting event page.
 *
 * @param v - The voting event.
 */
export function votingPreview(v: VotingEventDetail): Preview {
  const result = v.aprovada == null ? "sem resultado registrado" : v.aprovada ? "aprovada" : "rejeitada";
  const rows: PreviewLine[] = [{ label: v.nominal ? "Resultado registrado" : "Resultado registrado (votação simbólica)", value: result }];
  // A non-roll-call (symbolic) vote has no individual votes: the zeroed tally is not a result, so it is not shown.
  if (v.placar && v.nominal) {
    rows.push({
      label: "Placar",
      value: `Sim ${number(v.placar.sim)} · Não ${number(v.placar.nao)} · outros ${number(v.placar.outros)}`,
    });
  }
  return {
    overline: ["Votação", v.orgao?.sigla, data(v.data)].filter(Boolean).join(" · "),
    title: truncate(v.proposicao?.titulo ?? v.descricao, 90),
    text: truncate(v.descricao, 200),
    rows,
  };
}

/**
 * Preview of a legislative proposal page.
 *
 * @param p - The proposal.
 */
export function proposalPreview(p: LegislativeProposalDetail): Preview {
  const rows: PreviewLine[] = [];
  if (p.situacao) rows.push({ label: "Situação", value: truncate(p.situacao, 60) });
  return {
    overline: ["Proposição", p.tipo ?? p.siglaTipo, p.apresentacao ? `apresentada em ${data(p.apresentacao)}` : null].filter(Boolean).join(" · "),
    title: p.titulo,
    text: p.ementa ? truncate(p.ementa, 220) : undefined,
    rows,
  };
}

/**
 * Preview of a party page.
 *
 * @param d - The party.
 */
export function partyPreview(d: PartyDetail): Preview {
  return {
    overline: `Partido · ${term(d.legislatura)}`,
    title: `${d.partido.sigla} — ${d.partido.nome}`,
    rows: [
      { label: "Bancada atual", value: `${number(d.partido.bancada)} deputados` },
      { label: "Deputados que passaram pelo partido na legislatura", value: number(d.membros.length) },
    ],
  };
}

/**
 * Preview of a parliamentary front page.
 *
 * @param f - The front.
 */
export function frontPreview(f: ParliamentaryFrontDetail): Preview {
  const rows: PreviewLine[] = [{ label: "Membros", value: number(f.membros.length) }];
  if (f.coordenador?.nome) rows.push({ label: "Coordenação", value: f.coordenador.nome });
  return { overline: `Frente parlamentar · ${term(f.legislatura)}`, title: truncate(f.titulo, 110), rows };
}

/**
 * Preview of a legislative body page.
 *
 * @param o - The legislative body.
 */
export function bodyPreview(o: LegislativeBodyDetail): Preview {
  return {
    overline: [o.tipo ?? "Órgão", String(o.ano)].join(" · "),
    title: truncate(`${o.sigla} — ${o.apelido ?? o.nome}`, 110),
    rows: [
      { label: "Membros", value: number(o.membros.length) },
      { label: `Reuniões realizadas em ${o.ano}`, value: number(o.reunioesRealizadas) },
    ],
  };
}

/** The API returns at most 100 deputies per supplier. */
export function supplierPreview(f: SupplierDetail): Preview {
  const deputies = f.porDeputado.length >= 100 ? "100 ou mais" : number(f.porDeputado.length);
  return {
    overline: `Fornecedor da cota parlamentar · ${f.ano}`,
    title: truncate(f.nome, 110),
    rows: [
      { label: `Recebido em ${f.ano}`, value: currency(f.total), reference: `${number(f.lancamentos)} lançamentos` },
      { label: "Deputados que pagaram", value: deputies },
    ],
  };
}

/** Pages without their own image (lists, analyses, About): one image per section, with a fixed sentence. */
export const SECTIONS: Record<string, { title: string; text: string }> = {
  inicio: {
    title: "Dados abertos da Câmara dos Deputados",
    text: "Despesas da cota parlamentar, votações, proposições e tramitações, com a regra de cálculo e a fonte de cada métrica.",
  },
  deputados: { title: "Deputados", text: "Gastos da cota, votos, proposições e atuação de cada deputado, com a mediana da Câmara como referência." },
  gastos: { title: "Gastos da cota parlamentar", text: "Despesas da cota por mês, categoria, partido e UF, com os fornecedores que mais receberam." },
  fornecedores: { title: "Fornecedores da cota", text: "Quem recebeu pagamentos da cota parlamentar, por ano e categoria." },
  votacoes: { title: "Votações", text: "Votações da Câmara com placar, orientações de bancada e votos individuais." },
  proposicoes: { title: "Proposições", text: "Projetos e demais proposições, com autores, temas, situação e tramitação." },
  partidos: { title: "Partidos", text: "Bancadas, coesão nas votações, alinhamento com o governo e gastos por partido." },
  orgaos: { title: "Comissões e órgãos", text: "Comissões e demais órgãos da Câmara, com membros e reuniões." },
  agenda: { title: "Agenda da Câmara", text: "Reuniões, sessões e audiências por semana." },
  frentes: {
    title: "Frentes parlamentares",
    text: "Frentes da legislatura, com coordenação e membros, e a sobreposição entre elas (deputados em comum).",
  },
  analises: { title: "Análises", text: "Proximidade de voto, gargalos da tramitação e valores incomuns na cota." },
  dados: {
    title: "Base para download",
    text: "Conjuntos completos em CSV, um arquivo por ano, com dicionário de dados e o hash de verificação de cada arquivo.",
  },
  sobre: { title: "Sobre o projeto", text: "Origem dos dados, regras de cálculo, limitações conhecidas e arquitetura do NexoPúblico." },
};

/**
 * Preview of a listing or analysis section; null for an unknown section.
 *
 * @param section - Section key (`deputados`, `gastos`…).
 */
export function sectionPreview(section: string): Preview | null {
  const s = SECTIONS[section];
  return s ? { overline: "", title: s.title, text: s.text, rows: [] } : null;
}
