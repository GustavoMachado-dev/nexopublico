import { data, currency, number, percentage } from "./formato";
import type { Profile } from "~/types/deputados";
import type { SupplierDetail } from "~/types/gastos";
import type { ParliamentaryFrontDetail } from "~/types/frentes";
import type { LegislativeBodyDetail } from "~/types/orgaos";
import type { PartyDetail } from "~/types/partidos";
import type { LegislativeProposalDetail } from "~/types/proposicoes";
import type { VotingEventDetail } from "~/types/votacoes";

/*
 * Content of the share previews (Open Graph image, description and alt text) for each kind of page. The same
 * facts as the page, with unit, period and the median as a reference when available; no text passes judgment.
 * Pure functions: the image is assembled in lib/imagem.server.tsx.
 */

export type PreviewLine = { rotulo: string; valor: string; referencia?: string };

export type Preview = {
  /** Line above the title: page kind and period. */
  sobretitulo: string;
  titulo: string;
  /** Optional paragraph (summary/ementa, section description). */
  texto?: string;
  linhas: PreviewLine[];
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
  const rows = p.linhas.map((l) => `${l.rotulo}: ${l.valor}${l.referencia ? ` (${l.referencia})` : ""}`);
  return [p.sobretitulo, p.titulo, p.texto, ...rows].filter(Boolean).join(". ") + ".";
}

/** Short description (meta description, og:description), up to 160 characters. */
export function previewDescription(p: Preview): string {
  const rows = p.linhas.map((l) => `${l.rotulo}: ${l.valor}${l.referencia ? ` (${l.referencia})` : ""}`);
  return truncate([p.texto, ...rows].filter(Boolean).join("; ") || p.sobretitulo, 160);
}

const term = (n: number) => `${n}ª legislatura`;

export function deputyPreview(p: Profile): Preview {
  const m = p.metricas;
  const median = p.comparacao.camara;
  const partyState = [p.mandatoAtual?.partido, p.mandatoAtual?.uf].filter(Boolean).join("-");
  const rows: PreviewLine[] = [
    { rotulo: "Gasto da cota na legislatura", valor: currency(m.gasto), referencia: `mediana da Câmara: ${currency(median.gasto)}` },
  ];
  if (m.presencaVotacoes.percentual != null) {
    rows.push({
      rotulo: "Presença em votações nominais do Plenário",
      valor: `${percentage(m.presencaVotacoes.percentual)} (${number(m.presencaVotacoes.parte)} de ${number(m.presencaVotacoes.total)})`,
      referencia: `mediana: ${percentage(median.presencaVotacoes)}`,
    });
  }
  return {
    sobretitulo: ["Câmara dos Deputados", partyState, term(p.legislatura)].filter(Boolean).join(" · "),
    titulo: p.nome,
    linhas: rows,
  };
}

export function votingPreview(v: VotingEventDetail): Preview {
  const result = v.aprovada == null ? "sem resultado registrado" : v.aprovada ? "aprovada" : "rejeitada";
  const rows: PreviewLine[] = [{ rotulo: v.nominal ? "Resultado registrado" : "Resultado registrado (votação simbólica)", valor: result }];
  // A non-roll-call (symbolic) vote has no individual votes: the zeroed tally is not a result, so it is not shown.
  if (v.placar && v.nominal) {
    rows.push({
      rotulo: "Placar",
      valor: `Sim ${number(v.placar.sim)} · Não ${number(v.placar.nao)} · outros ${number(v.placar.outros)}`,
    });
  }
  return {
    sobretitulo: ["Votação", v.orgao?.sigla, data(v.data)].filter(Boolean).join(" · "),
    titulo: truncate(v.proposicao?.titulo ?? v.descricao, 90),
    texto: truncate(v.descricao, 200),
    linhas: rows,
  };
}

export function proposalPreview(p: LegislativeProposalDetail): Preview {
  const rows: PreviewLine[] = [];
  if (p.situacao) rows.push({ rotulo: "Situação", valor: truncate(p.situacao, 60) });
  return {
    sobretitulo: ["Proposição", p.tipo ?? p.siglaTipo, p.apresentacao ? `apresentada em ${data(p.apresentacao)}` : null]
      .filter(Boolean)
      .join(" · "),
    titulo: p.titulo,
    texto: p.ementa ? truncate(p.ementa, 220) : undefined,
    linhas: rows,
  };
}

export function partyPreview(d: PartyDetail): Preview {
  return {
    sobretitulo: `Partido · ${term(d.legislatura)}`,
    titulo: `${d.partido.sigla} — ${d.partido.nome}`,
    linhas: [
      { rotulo: "Bancada atual", valor: `${number(d.partido.bancada)} deputados` },
      { rotulo: "Deputados que passaram pelo partido na legislatura", valor: number(d.membros.length) },
    ],
  };
}

export function frontPreview(f: ParliamentaryFrontDetail): Preview {
  const rows: PreviewLine[] = [{ rotulo: "Membros", valor: number(f.membros.length) }];
  if (f.coordenador?.nome) rows.push({ rotulo: "Coordenação", valor: f.coordenador.nome });
  return { sobretitulo: `Frente parlamentar · ${term(f.legislatura)}`, titulo: truncate(f.titulo, 110), linhas: rows };
}

export function bodyPreview(o: LegislativeBodyDetail): Preview {
  return {
    sobretitulo: [o.tipo ?? "Órgão", String(o.ano)].join(" · "),
    titulo: truncate(`${o.sigla} — ${o.apelido ?? o.nome}`, 110),
    linhas: [
      { rotulo: "Membros", valor: number(o.membros.length) },
      { rotulo: `Reuniões realizadas em ${o.ano}`, valor: number(o.reunioesRealizadas) },
    ],
  };
}

/** The API returns at most 100 deputies per supplier. */
export function supplierPreview(f: SupplierDetail): Preview {
  const deputies = f.porDeputado.length >= 100 ? "100 ou mais" : number(f.porDeputado.length);
  return {
    sobretitulo: `Fornecedor da cota parlamentar · ${f.ano}`,
    titulo: truncate(f.nome, 110),
    linhas: [
      { rotulo: `Recebido em ${f.ano}`, valor: currency(f.total), referencia: `${number(f.lancamentos)} lançamentos` },
      { rotulo: "Deputados que pagaram", valor: deputies },
    ],
  };
}

/** Pages without their own image (lists, analyses, About): one image per section, with a fixed sentence. */
export const SECTIONS: Record<string, { titulo: string; texto: string }> = {
  inicio: {
    titulo: "Dados abertos da Câmara dos Deputados",
    texto: "Despesas da cota parlamentar, votações, proposições e tramitações, com a regra de cálculo e a fonte de cada métrica.",
  },
  deputados: { titulo: "Deputados", texto: "Gastos da cota, votos, proposições e atuação de cada deputado, com a mediana da Câmara como referência." },
  gastos: { titulo: "Gastos da cota parlamentar", texto: "Despesas da cota por mês, categoria, partido e UF, com os fornecedores que mais receberam." },
  fornecedores: { titulo: "Fornecedores da cota", texto: "Quem recebeu pagamentos da cota parlamentar, por ano e categoria." },
  votacoes: { titulo: "Votações", texto: "Votações da Câmara com placar, orientações de bancada e votos individuais." },
  proposicoes: { titulo: "Proposições", texto: "Projetos e demais proposições, com autores, temas, situação e tramitação." },
  partidos: { titulo: "Partidos", texto: "Bancadas, coesão nas votações, alinhamento com o governo e gastos por partido." },
  orgaos: { titulo: "Comissões e órgãos", texto: "Comissões e demais órgãos da Câmara, com membros e reuniões." },
  agenda: { titulo: "Agenda da Câmara", texto: "Reuniões, sessões e audiências por semana." },
  frentes: {
    titulo: "Frentes parlamentares",
    texto: "Frentes da legislatura, com coordenação e membros, e a sobreposição entre elas (deputados em comum).",
  },
  analises: { titulo: "Análises", texto: "Proximidade de voto, gargalos da tramitação e valores incomuns na cota." },
  dados: {
    titulo: "Base para download",
    texto: "Conjuntos completos em CSV, um arquivo por ano, com dicionário de dados e o hash de verificação de cada arquivo.",
  },
  sobre: { titulo: "Sobre o projeto", texto: "Origem dos dados, regras de cálculo, limitações conhecidas e arquitetura do NexoPúblico." },
};

export function sectionPreview(section: string): Preview | null {
  const s = SECTIONS[section];
  return s ? { sobretitulo: "NexoPúblico", titulo: s.titulo, texto: s.texto, linhas: [] } : null;
}
