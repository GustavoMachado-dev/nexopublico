/**
 * Types of the legislative proposals domain: list, proceedings, detail.
 *
 * @module ~/types/proposals
 * @layer contract
 */
import type { DeputyRef, LegislativeBodyRef, LegislativeProposalRef, VotingEventRef } from "./common";

/** A legislative proposal in the list (/api/proposicoes). */
export type LegislativeProposal = {
  id: number;
  titulo: string;
  tipo: string | null;
  ementa: string | null;
  apresentacao: string | null;
  situacao: string | null;
  orgaoAtual: string | null;
  ultimaTramitacao: string | null;
  diasSemMovimentacao: number | null;
  primeiroAutor: string | null;
};

/** One step of a proposal's proceedings. */
export type ProcessingStep = {
  sequencia: number;
  dataHora: string | null;
  orgao: string | null;
  tipo: string | null;
  situacao: string | null;
  despacho: string | null;
};

/** A legislative proposal's page data (/api/proposicoes/{id}). */
export type LegislativeProposalDetail = {
  id: number;
  titulo: string;
  siglaTipo: string;
  tipo: string | null;
  numero: number;
  ano: number;
  ementa: string | null;
  palavrasChave: string[];
  apresentacao: string | null;
  situacao: string | null;
  orgaoAtual: LegislativeBodyRef | null;
  relator: DeputyRef | null;
  regime: string | null;
  despacho: string | null;
  ultimaTramitacao: string | null;
  diasSemMovimentacao: number | null;
  urlInteiroTeor: string | null;
  principal: LegislativeProposalRef | null;
  apensadas: number;
  autores: { nome: string; deputadoId: number | null; tipo: string | null; proponente: boolean }[];
  temas: string[];
  tramitacoes: ProcessingStep[];
  votacoes: VotingEventRef[];
};
