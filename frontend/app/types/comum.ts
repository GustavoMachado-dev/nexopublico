/**
 * Types shared across domains: compact references (how each entity appears "embedded" in another) and
 * pagination. Dates arrive as ISO; amounts in reais arrive as numbers; percentages range from 0 to 100.
 */

/** Percentage with its base, to display "87,3% (412 de 472)". */
export type Indicator = { percentual: number | null; parte: number; total: number };

export type DeputyRef = { id: number; nome: string | null; partido: string | null; uf: string | null };
export type LegislativeBodyRef = { id: number; sigla: string; nome: string };
export type LegislativeProposalRef = { id: number; titulo: string; ementa: string | null };
/** Voting outcome: the one reported by the Chamber or, without it, what the description says ("Mantido o texto"). */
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
