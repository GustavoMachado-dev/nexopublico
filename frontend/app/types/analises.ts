/** Tipos do domínio análises: mapa de proximidade de voto, sobreposição de frentes, gargalos de tramitação. */
import type { DeputadoRef, FrenteRef, OrgaoRef } from "./comum";

export type MapaProximidade = {
  legislatura: number;
  votacoes: number;
  deputados: number;
  varianciaExplicada: number;
  pontos: { deputado: DeputadoRef; x: number; y: number; votacoes: number }[];
};

export type Sobreposicao = { frenteA: FrenteRef; frenteB: FrenteRef; jaccard: number; membrosEmComum: number };

export type Gargalo = {
  orgao: OrgaoRef;
  passagens: number;
  medianaDias: number;
  p90Dias: number;
  paradasAgora: number;
};
