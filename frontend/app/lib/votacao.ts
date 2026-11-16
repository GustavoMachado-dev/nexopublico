import type { LegislativeProposalRef, VotingOutcome } from "~/types/comum";

/** Texto do resultado da votação ("Texto mantido"); null quando a Câmara não informa nem a descrição diz. */
export const RESULT_LABEL: Record<VotingOutcome, string> = {
  APROVADA: "Aprovada",
  REJEITADA: "Rejeitada",
  TEXTO_MANTIDO: "Texto mantido",
  TEXTO_SUPRIMIDO: "Texto suprimido",
};

/** Valor do parâmetro de filtro para cada resultado ("texto-mantido"). */
export const RESULT_PARAMETER: Record<VotingOutcome, string> = {
  APROVADA: "aprovada",
  REJEITADA: "rejeitada",
  TEXTO_MANTIDO: "texto-mantido",
  TEXTO_SUPRIMIDO: "texto-suprimido",
};

const PROPOSAL_ACRONYM = /\s-\s((?:PL|PLP|PEC|MPV|PDL|PLN|PRC|PLV)\s\d+\/\d{4})\s*$/;

/**
 * Como nomear uma votação para quem não conhece as siglas internas da Câmara: pelo projeto em jogo, com o tipo
 * da votação ao lado. "DTQ 11/0" (ementa "Destaque de Emenda - PLP 128/2025") vira
 * { principal: "PLP 128/2025", detalhe: "Destaque de Emenda (DTQ 11/0)" }.
 *
 * @param obj   O que foi votado (destaque, requerimento, o próprio projeto).
 * @param affected Proposições afetadas, quando a resposta as traz.
 */
export function votingTitle(obj: LegislativeProposalRef | null, affected: readonly LegislativeProposalRef[] = []): { principal: string | null; detalhe: string | null } {
  if (!obj) return { principal: affected[0]?.titulo ?? null, detalhe: null };
  const kind = obj.ementa?.split(" - ")[0]?.trim() || null;
  const other = affected.find((a) => a.id !== obj.id);
  if (other) return { principal: other.titulo, detalhe: kind ? `${kind} (${obj.titulo})` : obj.titulo };
  const acronym = obj.ementa?.match(PROPOSAL_ACRONYM)?.[1];
  if (acronym && acronym !== obj.titulo) return { principal: acronym, detalhe: kind ? `${kind} (${obj.titulo})` : obj.titulo };
  return { principal: obj.titulo, detalhe: null };
}

/** Situação da proposição em forma curta: o trecho antes de " - " ("Aguardando Designação"). */
export function shortStatus(situation: string | null | undefined): string | null {
  if (!situation) return null;
  return situation.split(" - ")[0].trim();
}
