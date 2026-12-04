/**
 * Types shared across domains: compact references (how each entity appears "embedded" in another) and
 * pagination. Dates arrive as ISO; amounts in reais arrive as numbers; percentages range from 0 to 100.
 *
 * @module ~/types/common
 * @layer contract
 */

/** Percentage with its base, to display "87,3% (412 de 472)". */
export type Indicator = { percentual: number | null; parte: number; total: number };

/** A deputy embedded in another resource. */
export type DeputyRef = { id: number; nome: string | null; partido: string | null; uf: string | null };
/** A legislative body embedded in another resource. */
export type LegislativeBodyRef = { id: number; sigla: string; nome: string };
/** A legislative proposal embedded in another resource. */
export type LegislativeProposalRef = { id: number; titulo: string; ementa: string | null };
/** Voting outcome: the one reported by the Chamber or, without it, what the description says ("Mantido o texto"). */
export type VotingOutcome = "APROVADA" | "REJEITADA" | "TEXTO_MANTIDO" | "TEXTO_SUPRIMIDO";

/** A voting event embedded in another resource. */
export type VotingEventRef = {
  id: string;
  data: string;
  orgao: string;
  descricao: string;
  aprovada: boolean | null;
  resultado: VotingOutcome | null;
};
/** A parliamentary front embedded in another resource. */
export type ParliamentaryFrontRef = { id: number; titulo: string };
/** A filter value: id, optional acronym and name. */
export type Item = { id: string; sigla: string | null; nome: string };

/**
 * One page of a paginated API list.
 *
 * @typeParam T - Item type.
 */
export type Page<T> = {
  itens: T[];
  pagina: number;
  itensPorPagina: number;
  total: number;
  totalPaginas: number;
};
