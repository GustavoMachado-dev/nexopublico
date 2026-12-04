/**
 * Types of the deputies domain: list, profile, the deputy's spending/votes/proposals, comparison.
 *
 * @module ~/types/deputies
 * @layer contract
 */
import type { DeputyRef, ParliamentaryFrontRef, Indicator, LegislativeBodyRef, Page, LegislativeProposalRef, VotingOutcome } from "./common";
import type { Category } from "./spending";

/** A deputy's metrics in the term (spending, attendance, loyalty, alignment, proposals). */
export type Metrics = {
  gasto: number;
  lancamentos: number;
  presencaVotacoes: Indicator;
  fidelidadePartidaria: Indicator;
  alinhamentoGoverno: Indicator;
  presencaReunioes: Indicator;
  proposicoesApresentadas: number;
  proposicoesTransformadas: number;
};

/** Chamber medians of the metrics, for comparison. */
export type Medians = {
  gasto: number | null;
  presencaVotacoes: number | null;
  fidelidadePartidaria: number | null;
  alinhamentoGoverno: number | null;
  presencaReunioes: number | null;
  proposicoesApresentadas: number | null;
};

/** A deputy in the list (/api/deputados), with metrics and monthly spending. */
export type DeputyListing = {
  id: number;
  nome: string;
  partido: string | null;
  uf: string | null;
  situacao: string | null;
  urlFoto: string | null;
  metricas: Metrics;
  /** Monthly spending (reais) for the most recent year with data in the legislative term; null without spending. */
  gastoMensal: { ano: number; valores: number[] } | null;
};

/** Values of each metric across the legislative term's deputies, in ascending order (the basis for the medians). */
export type Distribution = {
  legislatura: number;
  gasto: number[];
  presencaVotacoes: number[];
  fidelidadePartidaria: number[];
  alinhamentoGoverno: number[];
  presencaReunioes: number[];
  proposicoesApresentadas: number[];
};

/** A mandate of the deputy's trajectory. */
export type Mandate = {
  legislatura: number;
  partido: string | null;
  uf: string | null;
  situacao: string | null;
  condicao: string | null;
  inicio: string | null;
  fim: string | null;
};

/** A deputy's profile (/api/deputados/{id}). */
export type Profile = {
  id: number;
  nome: string;
  nomeCivil: string | null;
  sexo: string | null;
  nascimento: string | null;
  falecimento: string | null;
  naturalidade: { uf: string | null; municipio: string | null } | null;
  email: string | null;
  website: string | null;
  redesSociais: string[];
  urlFoto: string | null;
  legislaturaInicial: number | null;
  legislaturaFinal: number | null;
  mandatoAtual: Mandate | null;
  legislatura: number;
  metricas: Metrics;
  comparacao: { camara: Medians; partido: Medians | null };
  frentes: number;
  comissoesAtuais: number;
  relatorias: number;
};

/** A deputy's vote with the party and Government guidance. */
export type DeputyVote = {
  votacaoId: string;
  data: string;
  orgao: string;
  descricao: string;
  proposicao: LegislativeProposalRef | null;
  voto: string;
  orientacaoPartido: string | null;
  orientacaoGoverno: string | null;
  divergiuDoPartido: boolean;
  aprovada: boolean | null;
  resultado: VotingOutcome | null;
};

/** A legislative proposal authored or co-signed by the deputy. */
export type Authorship = {
  proposicaoId: number;
  titulo: string;
  ementa: string | null;
  apresentacao: string | null;
  situacao: string | null;
  proponente: boolean;
  ordemAssinatura: number;
};

/** A deputy's legislative bodies, fronts and rapporteurships. */
export type Activity = {
  legislatura: number;
  orgaos: { orgao: LegislativeBodyRef; cargo: string | null; inicio: string | null; fim: string | null; atual: boolean }[];
  frentes: { frente: ParliamentaryFrontRef; cargo: string | null }[];
  relatorias: number;
};

/** A deputy who votes similarly, with the agreement and the votes in common. */
export type SimilarDeputy = { deputado: DeputyRef; concordancia: number; votacoesEmComum: number };

/** Comparison of deputies (/api/deputados/comparar): profiles, agreement and spending. */
export type DeputyComparison = {
  legislatura: number;
  deputados: Profile[];
  concordancia: { deputadoA: number; deputadoB: number; concordancia: number | null; votacoesEmComum: number }[];
  /** Year of the spending (null if not requested). */
  ano: number | null;
  gastos: ComparedSpending[];
};

/** One deputy's spending by category in a comparison. */
export type ComparedSpending = { deputadoId: number; porCategoria: Category[] };

/** A deputy's spending page data (/api/deputados/{id}/gastos). */
export type DeputySpendingView = {
  deputado: { id: number; nome: string };
  periodo: { ano: number; mes: number | null };
  resumo: { totalLiquido: number; lancamentos: number; medianaCamaraAnual: number | null };
  porCategoria: Category[];
  /** The 12 months of the year, even with the month filter. */
  porMes: { mes: number; total: number }[];
  lancamentos: Page<Entry>;
};

/** One allowance expense entry, with the outlier assessment. */
export type Entry = {
  data: string | null;
  mes: number;
  categoriaId: number;
  categoria: string;
  fornecedor: string | null;
  cnpjCpf: string | null;
  numDocumento: string | null;
  valorDocumento: number | null;
  valorGlosa: number | null;
  valorLiquido: number;
  urlDocumento: string | null;
  acimaDoPadrao: boolean;
};
