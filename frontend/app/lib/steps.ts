/**
 * Stage of the legislative process the proposal is in, based on its current status and legislative body. Applies
 * to the kinds that can become law and follow the ordinary procedure (PL, PLP, PEC, PDL). Statuses that do not
 * indicate a stage (archived, attached, withdrawn...) return null: the page shows only the status, with no timeline.
 *
 * @module ~/lib/steps
 * @layer shared
 */

/** One stage of the legislative process and where the proposal stands relative to it. */
export type Step = { name: string; state: "done" | "current" | "upcoming" };

type Phase = "presentation" | "committees" | "plenary" | "postPlenary" | "senate" | "sanction" | "law";

const KINDS = new Set(["PL", "PLP", "PEC", "PDL"]);

const SUBMISSION = [
  /^Aguardando Despacho do Presidente/,
  /^Aguardando Encaminhamento$/,
  /^Aguardando Autorização do Despacho$/,
  /^Aguardando análise do Presidente da Câmara/,
  /^Aguardando Recebimento$/,
];
const COMMITTEES = [
  /^Aguardando Parecer$/,
  /^Aguardando Designação/,
  /^Aguardando Análise de Parecer$/,
  /^Aguardando Vistas$/,
  /^Aguardando (Criação|Constituição) de Comissão Temporária$/,
];
const PLENARY = [/^Aguardando Redação Final$/, /^Aguardando Envio à Redação Final$/];
const POST_PLENARY = [/^Aguardando Autógrafos na Mesa$/];
const SENATE = [/^Aguardando Apreciação pelo Senado Federal$/, /^Aguardando Envio ao Senado Federal$/];
const SANCTION = [/^Aguardando Sanção$/, /^Aguardando Envio ao Executivo$/];

const house = (situation: string, defaultValues: RegExp[]) => defaultValues.some((p) => p.test(situation));

function phase(situation: string, body: string | null): Phase | null {
  if (situation === "Transformado em Norma Jurídica") return "law";
  if (house(situation, SANCTION)) return "sanction";
  if (house(situation, SENATE)) return "senate";
  if (house(situation, POST_PLENARY)) return "postPlenary";
  if (house(situation, PLENARY)) return "plenary";
  if (situation === "Pronta para Pauta" || situation === "Aguardando Deliberação") return body === "PLEN" ? "plenary" : "committees";
  if (house(situation, COMMITTEES)) return "committees";
  if (house(situation, SUBMISSION)) return "presentation";
  return null;
}

/**
 * Stages of the legislative process with the current one marked; null for kinds without this model or an unknown
 * status.
 *
 * @param kindAcronym - PL, PLP, PEC...
 * @param situation - Current status, as provided by the Chamber.
 * @param body - Acronym of the current legislative body (PLEN, CCJC...).
 * @param fromSenate - The proposal came from the Senate (the Chamber is the reviewing house).
 */
export function proposalSteps(kindAcronym: string, situation: string | null, body: string | null, fromSenate: boolean): Step[] | null {
  if (!KINDS.has(kindAcronym) || !situation) return null;
  const f = phase(situation.trim(), body);
  if (f == null) return null;
  // The return to the Senate of a bill that came from there (Chamber amendments) does not fit this line: no timeline.
  if (fromSenate && f === "senate") return null;

  const final = kindAcronym === "PEC" ? "Promulgação" : "Sanção";
  const names = fromSenate
    ? ["Senado (origem)", "Chegada à Câmara", "Comissões", "Plenário", final]
    : ["Apresentação", "Comissões", "Plenário", "Senado", final];
  // Index of the current stage in each sequence; "law" completes all of them.
  const index: Record<Phase, number> = fromSenate
    ? { presentation: 1, committees: 2, plenary: 3, postPlenary: 4, senate: -1, sanction: 4, law: 5 }
    : { presentation: 0, committees: 1, plenary: 2, postPlenary: 3, senate: 3, sanction: 4, law: 5 };
  const current = index[f];
  return names.map((name, i) => ({ name, state: i < current ? "done" : i === current ? "current" : "upcoming" }));
}

/** The first author is the Federal Senate (e.g. "Senado Federal - Rogério Carvalho"). */
export function cameFromSenate(authors: readonly { nome: string }[]): boolean {
  return authors.some((a) => /^Senado Federal\b/i.test(a.nome));
}
