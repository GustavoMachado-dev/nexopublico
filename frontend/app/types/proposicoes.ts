/** Tipos do domínio proposições: listagem, tramitação, detalhe. */
import type { DeputadoRef, OrgaoRef, ProposicaoRef, VotacaoRef } from "./comum";

export type Proposicao = {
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

export type Tramitacao = {
  sequencia: number;
  dataHora: string | null;
  orgao: string | null;
  tipo: string | null;
  situacao: string | null;
  despacho: string | null;
};

export type ProposicaoDetalhe = {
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
  orgaoAtual: OrgaoRef | null;
  relator: DeputadoRef | null;
  regime: string | null;
  despacho: string | null;
  ultimaTramitacao: string | null;
  diasSemMovimentacao: number | null;
  urlInteiroTeor: string | null;
  principal: ProposicaoRef | null;
  apensadas: number;
  autores: { nome: string; deputadoId: number | null; tipo: string | null; proponente: boolean }[];
  temas: string[];
  tramitacoes: Tramitacao[];
  votacoes: VotacaoRef[];
};
