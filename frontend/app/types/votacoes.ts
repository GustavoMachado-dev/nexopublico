/** Tipos do domínio votações: lista, detalhe, placar por partido, votos individuais. */
import type { DeputadoRef, OrgaoRef, ProposicaoRef, ResultadoVotacao } from "./comum";

export type Placar = { sim: number | null; nao: number | null; outros: number | null };

export type Votacao = {
  id: string;
  data: string;
  orgao: string;
  descricao: string;
  proposicao: ProposicaoRef | null;
  aprovada: boolean | null;
  resultado: ResultadoVotacao | null;
  placar: Placar | null;
  nominal: boolean;
};

export type PartidoNaVotacao = {
  partido: string;
  sim: number;
  nao: number;
  abstencao: number;
  obstrucao: number;
  orientacao: string | null;
  coesao: number | null;
};

export type VotoIndividual = { deputado: DeputadoRef; voto: string };

export type VotacaoDetalhe = {
  id: string;
  data: string;
  registro: string | null;
  orgao: OrgaoRef | null;
  eventoId: number | null;
  descricao: string;
  aprovada: boolean | null;
  resultado: ResultadoVotacao | null;
  placar: Placar | null;
  nominal: boolean;
  proposicao: ProposicaoRef | null;
  proposicoesAfetadas: ProposicaoRef[];
  orientacoes: { bancada: string; orientacao: string }[];
  partidos: PartidoNaVotacao[];
  votos: VotoIndividual[];
  dissidentes: VotoIndividual[];
};
