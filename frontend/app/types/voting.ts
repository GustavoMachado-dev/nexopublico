/** Types of the voting events domain: list, detail, party vote tally, individual votes. */
import type { DeputyRef, LegislativeBodyRef, LegislativeProposalRef, VotingOutcome } from "./common";

export type VoteTally = { sim: number | null; nao: number | null; outros: number | null };

export type VotingEvent = {
  id: string;
  data: string;
  orgao: string;
  descricao: string;
  proposicao: LegislativeProposalRef | null;
  aprovada: boolean | null;
  resultado: VotingOutcome | null;
  placar: VoteTally | null;
  nominal: boolean;
};

export type PartyInVotingEvent = {
  partido: string;
  sim: number;
  nao: number;
  abstencao: number;
  obstrucao: number;
  orientacao: string | null;
  coesao: number | null;
};

export type IndividualVote = { deputado: DeputyRef; voto: string };

export type VotingEventDetail = {
  id: string;
  data: string;
  registro: string | null;
  orgao: LegislativeBodyRef | null;
  eventoId: number | null;
  descricao: string;
  aprovada: boolean | null;
  resultado: VotingOutcome | null;
  placar: VoteTally | null;
  nominal: boolean;
  proposicao: LegislativeProposalRef | null;
  proposicoesAfetadas: LegislativeProposalRef[];
  orientacoes: { bancada: string; orientacao: string }[];
  partidos: PartyInVotingEvent[];
  votos: IndividualVote[];
  dissidentes: IndividualVote[];
};
