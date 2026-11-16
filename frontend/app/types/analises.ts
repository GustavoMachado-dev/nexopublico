/** Tipos do domínio análises: mapa de proximidade de voto, sobreposição de frentes, gargalos de tramitação. */
import type { DeputyRef, ParliamentaryFrontRef, LegislativeBodyRef } from "./comum";

export type ProximityMap = {
  legislatura: number;
  votacoes: number;
  deputados: number;
  /** Fração da variação das distâncias que o plano mostra; `varianciaX` e `varianciaY` são a parte de cada eixo. */
  varianciaExplicada: number;
  varianciaX: number;
  varianciaY: number;
  /** `grupos[i]` é o grupo do deputado em `agrupamentos[i]`. */
  pontos: { deputado: DeputyRef; x: number; y: number; votacoes: number; grupos: number[] }[];
  agrupamentos: Clustering[];
  /** Silhueta média de cada número de grupos testado (inclusive os que não vão para o mapa). */
  silhuetas: { k: number; valor: number }[];
  kSugerido: number;
  partidos: { partido: string; deputados: number; concordanciaInterna: number | null }[];
};

export type Clustering = { k: number; silhueta: number; grupos: VoteGroup[] };

/** `concordancia[j]`: concordância média com os membros do grupo j; na própria posição, a interna. */
export type VoteGroup = { indice: number; deputados: number; medoide: DeputyRef; concordancia: (number | null)[] };

export type Overlap = {
  frenteA: ParliamentaryFrontRef;
  frenteB: ParliamentaryFrontRef;
  jaccard: number;
  membrosEmComum: number;
  membrosA: number;
  membrosB: number;
};

export type Bottleneck = {
  orgao: LegislativeBodyRef;
  passagens: number;
  medianaDias: number;
  p90Dias: number;
  paradasAgora: number;
};

/** Laboratório de outliers da cota: cada categoria de despesa é o grupo de comparação dos próprios lançamentos. */
export type OutlierLab = {
  ano: number;
  criterio: { metodo: OutlierMethod; parametro: number; escala: OutlierScale };
  categoria: number | null;
  lancamentos: number;
  avaliados: number;
  acima: number;
  valorAcima: number;
  categorias: CategoryOutliers[];
  /** Faixas em escala logarítmica da categoria escolhida; vazio sem categoria. */
  histograma: { inicio: number; fim: number; total: number; acima: number }[];
};

export type OutlierMethod = "MAD" | "IQR" | "PERCENTIL";
export type OutlierScale = "VALOR" | "LOG";

/** Valores em reais. `limite` é null quando a categoria não foi avaliada (menos de 30 lançamentos). */
export type CategoryOutliers = {
  id: number;
  nome: string;
  lancamentos: number;
  minimo: number;
  q1: number;
  mediana: number;
  q3: number;
  maximo: number;
  mad: number;
  limite: number | null;
  acima: number;
  valorAcima: number;
  observacao: "AMOSTRA_PEQUENA" | "MAD_ZERO_USOU_P90" | null;
};

export type UnusualEntry = {
  deputado: DeputyRef;
  categoriaId: number;
  categoria: string;
  fornecedorId: number | null;
  fornecedor: string | null;
  cnpjCpf: string | null;
  data: string | null;
  numDocumento: string | null;
  valor: number;
  limite: number;
  mediana: number;
  vezesLimite: number;
  vezesMediana: number;
  urlDocumento: string | null;
};
