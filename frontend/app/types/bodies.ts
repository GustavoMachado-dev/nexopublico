/** Types of the legislative bodies domain: list, detail (meetings, stalled proposals) and agenda (events). */
import type { DeputyRef, LegislativeProposalRef } from "./common";

export type LegislativeBody = {
  id: number;
  sigla: string;
  nome: string;
  tipo: string | null;
  situacao: string | null;
  membrosAtuais: number;
};

export type LegislativeBodyDetail = {
  id: number;
  sigla: string;
  nome: string;
  apelido: string | null;
  tipo: string | null;
  situacao: string | null;
  casa: string | null;
  sala: string | null;
  ano: number;
  membros: { deputado: DeputyRef; cargo: string | null; desde: string | null }[];
  reunioesRealizadas: number;
  reunioesCanceladas: number;
  presencaMedia: number | null;
  proposicoesAguardando: number;
  maisTempoParadas: { proposicao: LegislativeProposalRef; desde: string | null; dias: number }[];
};

export type LegislativeEvent = {
  id: number;
  inicio: string | null;
  fim: string | null;
  tipo: string | null;
  situacao: string | null;
  descricao: string | null;
  local: string | null;
  orgaos: string[];
  urlPauta: string | null;
};
