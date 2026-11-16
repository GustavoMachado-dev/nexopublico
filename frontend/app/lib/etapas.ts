/**
 * Stage of the legislative process the proposal is in, based on its current status and legislative body. Applies
 * to the kinds that can become law and follow the ordinary procedure (PL, PLP, PEC, PDL). Statuses that do not
 * indicate a stage (archived, attached, withdrawn...) return null: the page shows only the status, with no timeline.
 */

export type Step = { nome: string; estado: "concluida" | "atual" | "futura" };

type Phase = "apresentacao" | "comissoes" | "plenario" | "posPlenario" | "senado" | "sancao" | "norma";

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
  if (situation === "Transformado em Norma Jurídica") return "norma";
  if (house(situation, SANCTION)) return "sancao";
  if (house(situation, SENATE)) return "senado";
  if (house(situation, POST_PLENARY)) return "posPlenario";
  if (house(situation, PLENARY)) return "plenario";
  if (situation === "Pronta para Pauta" || situation === "Aguardando Deliberação") return body === "PLEN" ? "plenario" : "comissoes";
  if (house(situation, COMMITTEES)) return "comissoes";
  if (house(situation, SUBMISSION)) return "apresentacao";
  return null;
}

/**
 * @param kindAcronym   PL, PLP, PEC...
 * @param situation    Current status, as provided by the Chamber.
 * @param body       Acronym of the current legislative body (PLEN, CCJC...).
 * @param fromSenate    The proposal came from the Senate (the Chamber is the reviewing house).
 */
export function proposalSteps(kindAcronym: string, situation: string | null, body: string | null, fromSenate: boolean): Step[] | null {
  if (!KINDS.has(kindAcronym) || !situation) return null;
  const f = phase(situation.trim(), body);
  if (f == null) return null;
  // The return to the Senate of a bill that came from there (Chamber amendments) does not fit this line: no timeline.
  if (fromSenate && f === "senado") return null;

  const final = kindAcronym === "PEC" ? "Promulgação" : "Sanção";
  const names = fromSenate
    ? ["Senado (origem)", "Chegada à Câmara", "Comissões", "Plenário", final]
    : ["Apresentação", "Comissões", "Plenário", "Senado", final];
  // Index of the current stage in each sequence; "norma" completes all of them.
  const index: Record<Phase, number> = fromSenate
    ? { apresentacao: 1, comissoes: 2, plenario: 3, posPlenario: 4, senado: -1, sancao: 4, norma: 5 }
    : { apresentacao: 0, comissoes: 1, plenario: 2, posPlenario: 3, senado: 3, sancao: 4, norma: 5 };
  const current = index[f];
  return names.map((name, i) => ({ nome: name, estado: i < current ? "concluida" : i === current ? "atual" : "futura" }));
}

/** The first author is the Federal Senate (e.g. "Senado Federal - Rogério Carvalho"). */
export function cameFromSenate(authors: readonly { nome: string }[]): boolean {
  return authors.some((a) => /^Senado Federal\b/i.test(a.nome));
}
