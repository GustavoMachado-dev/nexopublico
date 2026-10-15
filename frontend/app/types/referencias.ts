/** Tipos do domínio referências: valores de filtro, busca global e situação das cargas. */
import type { Item } from "./comum";

export type Referencias = {
  legislaturas: { id: number; inicio: string; fim: string | null }[];
  legislaturaAtual: number;
  ufs: Item[];
  partidos: Item[];
  temas: Item[];
  categoriasDespesa: Item[];
  tiposProposicao: Item[];
  situacoesProposicao: Item[];
  tiposEvento: Item[];
  comissoes: Item[];
};

export type Busca = {
  texto: string;
  deputados: Item[];
  proposicoes: Item[];
  partidos: Item[];
  orgaos: Item[];
  frentes: Item[];
  fornecedores: Item[];
};

export type SituacaoDados = {
  cargas: { recurso: string; ano: number | null; concluidaEm: string | null; linhas: number | null }[];
  totais: {
    deputados: number;
    proposicoes: number;
    votacoes: number;
    votos: number;
    despesas: number;
    eventos: number;
  };
};
