/**
 * Types of the parties domain: list and detail, with caucus size and migrations.
 *
 * @module ~/types/parties
 * @layer contract
 */
import type { DeputyRef, Indicator } from "./common";

/** A party in the list (/api/partidos). */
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

/** A deputy's entry into or exit from the party. */
export type Migration = { deputado: DeputyRef; outroPartido: string | null; data: string | null };

/** A party's page data (/api/partidos/{id}). */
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
