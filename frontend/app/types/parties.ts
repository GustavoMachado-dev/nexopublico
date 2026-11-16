/** Types of the parties domain: list and detail, with caucus size and migrations. */
import type { DeputyRef, Indicator } from "./common";

export type Party = {
  id: number;
  sigla: string;
  nome: string;
  bancada: number;
  coesaoMedia: number | null;
  alinhamentoGoverno: Indicator;
  gastoTotal: number | null;
  gastoMedioPorDeputado: number | null;
};

export type Migration = { deputado: DeputyRef; outroPartido: string | null; data: string | null };

export type PartyDetail = {
  partido: Party;
  numeroEleitoral: number | null;
  urlLogo: string | null;
  legislatura: number;
  membros: { deputado: DeputyRef; situacao: string | null }[];
  entradas: Migration[];
  saidas: Migration[];
  bancadaNoTempo: { mes: string; deputados: number }[];
};
