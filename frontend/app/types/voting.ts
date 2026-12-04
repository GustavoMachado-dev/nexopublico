/**
 * Types of the voting events domain: list, detail, party vote tally, individual votes.
 *
 * @module ~/types/voting
 * @layer contract
 */
import type { DeputyRef, LegislativeBodyRef, LegislativeProposalRef, VotingOutcome } from "./common";

/** Scoreboard of a voting event: Sim, Não and the rest. */
export type VoteTally = { sim: number | null; nao: number | null; outros: number | null };

/** A voting event in the list (/api/votacoes). */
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

/** A party's votes, guidance and cohesion in a voting event. */
export type PartyInVotingEvent = {
  partido: string;
  sim: number;
  nao: number;
  abstencao: number;
  obstrucao: number;
  orientacao: string | null;
  coesao: number | null;
};

/** One deputy's vote. */
export type IndividualVote = { deputado: DeputyRef; voto: string };

/** A voting event's page data (/api/votacoes/{id}). */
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
