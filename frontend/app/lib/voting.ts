/**
 * Voting event vocabulary: result labels and URL values, the event title and the short status text.
 *
 * @module ~/lib/voting
 * @layer shared
 */
import type { LegislativeProposalRef, VotingOutcome } from "~/types/common";

/** Voting outcome label ("Texto mantido"); null when neither the Chamber reports it nor the description says it. */
export const RESULT_LABEL: Record<VotingOutcome, string> = {
  APROVADA: "Aprovada",
  REJEITADA: "Rejeitada",
  TEXTO_MANTIDO: "Texto mantido",
  TEXTO_SUPRIMIDO: "Texto suprimido",
};

/** Filter parameter value for each outcome ("texto-mantido"). */
export const RESULT_PARAMETER: Record<VotingOutcome, string> = {
  APROVADA: "aprovada",
  REJEITADA: "rejeitada",
  TEXTO_MANTIDO: "texto-mantido",
  TEXTO_SUPRIMIDO: "texto-suprimido",
};

const PROPOSAL_ACRONYM = /\s-\s((?:PL|PLP|PEC|MPV|PDL|PLN|PRC|PLV)\s\d+\/\d{4})\s*$/;

/**
 * How to name a voting event for people who do not know the Chamber's internal acronyms: by the bill at stake, with
 * the kind of vote beside it. "DTQ 11/0" (ementa "Destaque de Emenda - PLP 128/2025") becomes
 * { principal: "PLP 128/2025", detalhe: "Destaque de Emenda (DTQ 11/0)" }.
 *
 * @param obj - What was voted on (amendment highlight, motion, the bill itself).
 * @param affected - Affected proposals, when the response includes them.
 */
export function votingTitle(
  obj: LegislativeProposalRef | null,
  affected: readonly LegislativeProposalRef[] = [],
): { principal: string | null; detail: string | null } {
  if (!obj) return { principal: affected[0]?.titulo ?? null, detail: null };
  const kind = obj.ementa?.split(" - ")[0]?.trim() || null;
  const other = affected.find((a) => a.id !== obj.id);
  if (other) return { principal: other.titulo, detail: kind ? `${kind} (${obj.titulo})` : obj.titulo };
  const acronym = obj.ementa?.match(PROPOSAL_ACRONYM)?.[1];
  if (acronym && acronym !== obj.titulo) return { principal: acronym, detail: kind ? `${kind} (${obj.titulo})` : obj.titulo };
  return { principal: obj.titulo, detail: null };
}

/** Short form of the proposal's status: the part before " - " ("Aguardando Designação"). */
export function shortStatus(situation: string | null | undefined): string | null {
  if (!situation) return null;
  return situation.split(" - ")[0].trim();
}
