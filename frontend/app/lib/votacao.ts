import type { ProposicaoRef, ResultadoVotacao } from "~/types/comum";

/** Texto do resultado da votação ("Texto mantido"); null quando a Câmara não informa nem a descrição diz. */
export const ROTULO_RESULTADO: Record<ResultadoVotacao, string> = {
  APROVADA: "Aprovada",
  REJEITADA: "Rejeitada",
  TEXTO_MANTIDO: "Texto mantido",
  TEXTO_SUPRIMIDO: "Texto suprimido",
};

/** Valor do parâmetro de filtro para cada resultado ("texto-mantido"). */
export const PARAMETRO_RESULTADO: Record<ResultadoVotacao, string> = {
  APROVADA: "aprovada",
  REJEITADA: "rejeitada",
  TEXTO_MANTIDO: "texto-mantido",
  TEXTO_SUPRIMIDO: "texto-suprimido",
};

const SIGLA_PROPOSICAO = /\s-\s((?:PL|PLP|PEC|MPV|PDL|PLN|PRC|PLV)\s\d+\/\d{4})\s*$/;

/**
 * Como nomear uma votação para quem não conhece as siglas internas da Câmara: pelo projeto em jogo, com o tipo
 * da votação ao lado. "DTQ 11/0" (ementa "Destaque de Emenda - PLP 128/2025") vira
 * { principal: "PLP 128/2025", detalhe: "Destaque de Emenda (DTQ 11/0)" }.
 *
 * @param objeto   O que foi votado (destaque, requerimento, o próprio projeto).
 * @param afetadas Proposições afetadas, quando a resposta as traz.
 */
export function tituloVotacao(objeto: ProposicaoRef | null, afetadas: readonly ProposicaoRef[] = []): { principal: string | null; detalhe: string | null } {
  if (!objeto) return { principal: afetadas[0]?.titulo ?? null, detalhe: null };
  const tipo = objeto.ementa?.split(" - ")[0]?.trim() || null;
  const afetada = afetadas.find((a) => a.id !== objeto.id);
  if (afetada) return { principal: afetada.titulo, detalhe: tipo ? `${tipo} (${objeto.titulo})` : objeto.titulo };
  const sigla = objeto.ementa?.match(SIGLA_PROPOSICAO)?.[1];
  if (sigla && sigla !== objeto.titulo) return { principal: sigla, detalhe: tipo ? `${tipo} (${objeto.titulo})` : objeto.titulo };
  return { principal: objeto.titulo, detalhe: null };
}

/** Situação da proposição em forma curta: o trecho antes de " - " ("Aguardando Designação"). */
export function situacaoCurta(situacao: string | null | undefined): string | null {
  if (!situacao) return null;
  return situacao.split(" - ")[0].trim();
}
