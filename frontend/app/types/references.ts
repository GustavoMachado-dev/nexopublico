/**
 * Types of the references domain: filter values, global search and data load status.
 *
 * @module ~/types/references
 * @layer contract
 */
import type { Item } from "./common";

/** Filter values (/api/referencias): terms, states, parties, topics, categories, kinds and situations. */
export type References = {
  legislaturas: { id: number; inicio: string; fim: string | null }[];
  legislaturaAtual: number;
  ufs: Item[];
  partidos: Item[];
  temas: Item[];
  categoriasDespesa: Item[];
  tiposProposicao: Item[];
  situacoesProposicao: Item[];
  tiposEvento: Item[];
  comissoes: Item[];
};

/** Global search result (/api/busca), by group. */
export type Search = {
  texto: string;
  deputados: Item[];
  proposicoes: Item[];
  partidos: Item[];
  orgaos: Item[];
  frentes: Item[];
  fornecedores: Item[];
};

/** Data load status (/api/sobre/dados). */
export type DataStatus = {
  /** Last completed data load of each dataset: URL and SHA-256 of the Chamber file (`sha256` null for API loads). */
  cargas: {
    recurso: string;
    ano: number | null;
    concluidaEm: string | null;
    linhas: number | null;
    cargaId: number;
    origem: string | null;
    sha256: string | null;
  }[];
  totais: {
    deputados: number;
    proposicoes: number;
    votacoes: number;
    votos: number;
    despesas: number;
    eventos: number;
  };
  /** Most recent data in the database: reference for the default periods (used by the API when a query omits them). */
  datas: { ultimaVotacao: string | null; ultimoEvento: string | null; anoDespesas: number | null; anoTramitacoes: number | null };
};

/** Status of a Chamber target (API or file portal), checked every 5 minutes by the backend. */
export type TargetState = {
  estado: "ONLINE" | "LENTA" | "INSTAVEL" | "FORA" | "SEM_DADOS";
  desde: string | null;
  verificadoEm: string | null;
  latenciaMs: number | null;
  detalhe: string | null;
  respondeuEm: string | null;
  /** When the Chamber last published the bulk files (files only). */
  publicadoEm: string | null;
};

/** File whose data load was rejected (reason `FORMATO` or `SANIDADE`) or that has a header warning (reason null). */
export type PendingItem = {
  recurso: string;
  ano: number | null;
  quando: string;
  motivo: "FORMATO" | "SANIDADE" | null;
  mensagem: string | null;
  ultimaBoaEm: string | null;
};

/** Status of the Chamber as a source (/api/sobre/fonte): API, file portal, rejected loads and missing years. */
export type SourceStatus = {
  api: TargetState;
  arquivos: TargetState;
  dadosAtualizadosEm: string | null;
  recusas: PendingItem[];
  avisos: PendingItem[];
  /** Years not loaded yet, newest first: the backend's automatic repair is loading them. Absent in older backends. */
  anosFaltando?: number[];
};

/** Visits: distinct browsers per day; over a longer period, the sum of the days. Pages: pages served. */
export type VisitsPeriod = { inicio: string | null; visitas: number; paginas: number };

/** Visit counts (/api/sobre/visitas) and origins. */
export type Visits = {
  hoje: VisitsPeriod;
  semana: VisitsPeriod;
  mes: VisitsPeriod;
  ano: VisitsPeriod;
  total: VisitsPeriod;
  /** First day with counting. */
  desde: string | null;
  origens: VisitOrigins;
};

/**
 * Last 30 days. Origin: Referer host of each browser's first page of the day; "" = direct or unknown;
 * "*" = others (below `minimoPorOrigem` in the period, or above the daily cap of origins).
 */
export type VisitOrigins = {
  inicio: string;
  fim: string;
  minimoPorOrigem: number;
  visitas: { tipo: "pagina" | "incorporado"; origem: string; visitas: number }[];
  arquivos: { tipo: "imagem" | "sitemap" | "feed" | "download"; detalhe: string; requisicoes: number }[];
};

/**
 * Registered audience: accounts with a complete profile by state, age group and usage profile. Groups with fewer
 * than 5 accounts are summed into `OUTROS`; `total` is null when there are fewer than 5 accounts (nothing published).
 */
export type PublicStats = {
  total: number | null;
  porUf: PublicGroup[];
  porFaixa: PublicGroup[];
  porPerfil: PublicGroup[];
  /** Accounts using each feature, in the same breakdowns; `contas` null below the threshold. */
  uso?: PublicUsage[];
};

/** Accounts that used a feature, by state, age range and profile. */
export type PublicUsage = {
  acao: "ALERTAS" | "CHAVES";
  contas: number | null;
  porUf: PublicGroup[];
  porFaixa: PublicGroup[];
  porPerfil: PublicGroup[];
};

/** Number of accounts in an aggregated group. */
export type PublicGroup = { grupo: string; contas: number };
