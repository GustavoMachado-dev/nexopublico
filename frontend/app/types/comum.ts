/**
 * Tipos compartilhados entre domínios: referências resumidas (como cada entidade aparece "embutida" em
 * outra) e paginação. Datas chegam em ISO; valores em reais chegam como número; percentuais vão de 0 a 100.
 */

/** Percentual com a sua base, para mostrar "87,3% (412 de 472)". */
export type Indicador = { percentual: number | null; parte: number; total: number };

export type DeputadoRef = { id: number; nome: string | null; partido: string | null; uf: string | null };
export type OrgaoRef = { id: number; sigla: string; nome: string };
export type ProposicaoRef = { id: number; titulo: string; ementa: string | null };
export type VotacaoRef = { id: string; data: string; orgao: string; descricao: string; aprovada: boolean | null };
export type FrenteRef = { id: number; titulo: string };
export type Item = { id: string; sigla: string | null; nome: string };

export type Pagina<T> = {
  itens: T[];
  pagina: number;
  itensPorPagina: number;
  total: number;
  totalPaginas: number;
};
