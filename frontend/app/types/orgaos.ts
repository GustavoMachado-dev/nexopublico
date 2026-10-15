/** Tipos do domínio órgãos: listagem, detalhe (reuniões, proposições paradas) e agenda (eventos). */
import type { DeputadoRef, ProposicaoRef } from "./comum";

export type Orgao = {
  id: number;
  sigla: string;
  nome: string;
  tipo: string | null;
  situacao: string | null;
  membrosAtuais: number;
};

export type OrgaoDetalhe = {
  id: number;
  sigla: string;
  nome: string;
  apelido: string | null;
  tipo: string | null;
  situacao: string | null;
  casa: string | null;
  sala: string | null;
  ano: number;
  membros: { deputado: DeputadoRef; cargo: string | null; desde: string | null }[];
  reunioesRealizadas: number;
  reunioesCanceladas: number;
  presencaMedia: number | null;
  proposicoesAguardando: number;
  maisTempoParadas: { proposicao: ProposicaoRef; desde: string | null; dias: number }[];
};

export type Evento = {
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
