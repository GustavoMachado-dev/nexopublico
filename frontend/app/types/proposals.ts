/** Types of the legislative proposals domain: list, proceedings, detail. */
import type { DeputyRef, LegislativeBodyRef, LegislativeProposalRef, VotingEventRef } from "./common";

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

export type ProcessingStep = {
  sequencia: number;
  dataHora: string | null;
  orgao: string | null;
  tipo: string | null;
  situacao: string | null;
  despacho: string | null;
};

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
