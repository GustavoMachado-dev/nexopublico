/** Types of the deputies domain: list, profile, the deputy's spending/votes/proposals, comparison. */
import type { DeputyRef, ParliamentaryFrontRef, Indicator, LegislativeBodyRef, Page, LegislativeProposalRef, VotingOutcome } from "./common";
import type { Category } from "./spending";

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

export type Medians = {
  gasto: number | null;
  presencaVotacoes: number | null;
  fidelidadePartidaria: number | null;
  alinhamentoGoverno: number | null;
  presencaReunioes: number | null;
  proposicoesApresentadas: number | null;
};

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

export type Mandate = {
  legislatura: number;
  partido: string | null;
  uf: string | null;
  situacao: string | null;
  condicao: string | null;
  inicio: string | null;
  fim: string | null;
};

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

export type Authorship = {
  proposicaoId: number;
  titulo: string;
  ementa: string | null;
  apresentacao: string | null;
  situacao: string | null;
  proponente: boolean;
  ordemAssinatura: number;
};

export type Activity = {
  legislatura: number;
  orgaos: { orgao: LegislativeBodyRef; cargo: string | null; inicio: string | null; fim: string | null; atual: boolean }[];
  frentes: { frente: ParliamentaryFrontRef; cargo: string | null }[];
  relatorias: number;
};

export type SimilarDeputy = { deputado: DeputyRef; concordancia: number; votacoesEmComum: number };

export type DeputyComparison = {
  legislatura: number;
  deputados: Profile[];
  concordancia: { deputadoA: number; deputadoB: number; concordancia: number | null; votacoesEmComum: number }[];
  /** Year of the spending (null if not requested). */
  ano: number | null;
  gastos: ComparedSpending[];
};

export type ComparedSpending = { deputadoId: number; porCategoria: Category[] };

export type DeputySpendingView = {
  deputado: { id: number; nome: string };
  periodo: { ano: number; mes: number | null };
  resumo: { totalLiquido: number; lancamentos: number; medianaCamaraAnual: number | null };
  porCategoria: Category[];
  /** The 12 months of the year, even with the month filter. */
  porMes: { mes: number; total: number }[];
  lancamentos: Page<Entry>;
};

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
