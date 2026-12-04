/**
 * Types of the analyses domain: voting proximity map, parliamentary front overlap, proceeding bottlenecks.
 *
 * @module ~/types/analyses
 * @layer contract
 */
import type { DeputyRef, ParliamentaryFrontRef, LegislativeBodyRef } from "./common";

/** Voting proximity map (/api/analises/proximidade): points, explained variance and voting groups. */
export type ProximityMap = {
  legislatura: number;
  votacoes: number;
  deputados: number;
  /** Fraction of the distance variance the plane shows; `varianciaX` and `varianciaY` are each axis's share. */
  varianciaExplicada: number;
  varianciaX: number;
  varianciaY: number;
  /** `grupos[i]` is the deputy's group in `agrupamentos[i]`. */
  pontos: { deputado: DeputyRef; x: number; y: number; votacoes: number; grupos: number[] }[];
  agrupamentos: Clustering[];
  /** Mean silhouette for each tested number of groups (including those that do not go on the map). */
  silhuetas: { k: number; valor: number }[];
  kSugerido: number;
  partidos: { partido: string; deputados: number; concordanciaInterna: number | null }[];
};

/** Voting groups for one number of groups (k), with the silhouette. */
export type Clustering = { k: number; silhueta: number; grupos: VoteGroup[] };

/** `concordancia[j]`: mean agreement with the members of group j; at the group's own position, the internal one. */
export type VoteGroup = { indice: number; deputados: number; medoide: DeputyRef; concordancia: (number | null)[] };

/** A pair of parliamentary fronts and their shared members (/api/analises/frentes). */
export type Overlap = {
  frenteA: ParliamentaryFrontRef;
  frenteB: ParliamentaryFrontRef;
  jaccard: number;
  membrosEmComum: number;
  membrosA: number;
  membrosB: number;
};

/** Time proposals spent in a legislative body (/api/analises/gargalos). */
export type Bottleneck = {
  orgao: LegislativeBodyRef;
  passagens: number;
  medianaDias: number;
  p90Dias: number;
  paradasAgora: number;
};

/** Allowance outlier lab: each expense category is the comparison group for its own expense entries. */
export type OutlierLab = {
  ano: number;
  criterio: { metodo: OutlierMethod; parametro: number; escala: OutlierScale };
  categoria: number | null;
  lancamentos: number;
  avaliados: number;
  acima: number;
  valorAcima: number;
  categorias: CategoryOutliers[];
  /** Log-scale bins of the chosen category; empty without a category. */
  histograma: { inicio: number; fim: number; total: number; acima: number }[];
};

/** Outlier detection method. */
export type OutlierMethod = "MAD" | "IQR" | "PERCENTIL";
/** Scale on which the outlier threshold is computed. */
export type OutlierScale = "VALOR" | "LOG";

/** Amounts in reais. `limite` is null when the category was not assessed (fewer than 30 expense entries). */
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

/** An expense entry above its category's threshold (/api/analises/outliers/lancamentos). */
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
