/**
 * Tipos compartilhados entre domínios: referências resumidas (como cada entidade aparece "embutida" em
 * outra) e paginação. Datas chegam em ISO; valores em reais chegam como número; percentuais vão de 0 a 100.
 */

/** Percentual com a sua base, para mostrar "87,3% (412 de 472)". */
export type Indicator = { percentual: number | null; parte: number; total: number };

export type DeputyRef = { id: number; nome: string | null; partido: string | null; uf: string | null };
export type LegislativeBodyRef = { id: number; sigla: string; nome: string };
export type LegislativeProposalRef = { id: number; titulo: string; ementa: string | null };
/** Resultado da votação: o informado pela Câmara ou, sem ele, o que a descrição diz ("Mantido o texto"). */
export type VotingOutcome = "APROVADA" | "REJEITADA" | "TEXTO_MANTIDO" | "TEXTO_SUPRIMIDO";

export type VotingEventRef = { id: string; data: string; orgao: string; descricao: string; aprovada: boolean | null; resultado: VotingOutcome | null };
export type ParliamentaryFrontRef = { id: number; titulo: string };
export type Item = { id: string; sigla: string | null; nome: string };

export type Page<T> = {
  itens: T[];
  pagina: number;
  itensPorPagina: number;
  total: number;
  totalPaginas: number;
};
