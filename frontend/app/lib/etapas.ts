/**
 * Etapa do processo legislativo em que a proposição está, a partir da situação e do órgão atuais. Vale para os
 * tipos que podem virar norma e seguem o rito comum (PL, PLP, PEC, PDL). Situações que não indicam etapa
 * (arquivada, apensada, retirada...) devolvem null: a página mostra só a situação, sem linha do tempo.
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
 * @param situation    Situação atual, como vem da Câmara.
 * @param body       Sigla do órgão atual (PLEN, CCJC...).
 * @param fromSenate    A proposição veio do Senado (a Câmara é a casa revisora).
 */
export function proposalSteps(kindAcronym: string, situation: string | null, body: string | null, fromSenate: boolean): Step[] | null {
  if (!KINDS.has(kindAcronym) || !situation) return null;
  const f = phase(situation.trim(), body);
  if (f == null) return null;
  // A volta ao Senado de um projeto que veio de lá (emendas da Câmara) não cabe nesta linha: sem linha do tempo.
  if (fromSenate && f === "senado") return null;

  const final = kindAcronym === "PEC" ? "Promulgação" : "Sanção";
  const names = fromSenate
    ? ["Senado (origem)", "Chegada à Câmara", "Comissões", "Plenário", final]
    : ["Apresentação", "Comissões", "Plenário", "Senado", final];
  // Índice da etapa atual em cada sequência; "norma" conclui todas.
  const index: Record<Phase, number> = fromSenate
    ? { apresentacao: 1, comissoes: 2, plenario: 3, posPlenario: 4, senado: -1, sancao: 4, norma: 5 }
    : { apresentacao: 0, comissoes: 1, plenario: 2, posPlenario: 3, senado: 3, sancao: 4, norma: 5 };
  const current = index[f];
  return names.map((name, i) => ({ nome: name, estado: i < current ? "concluida" : i === current ? "atual" : "futura" }));
}

/** O primeiro autor é o Senado Federal (ex.: "Senado Federal - Rogério Carvalho"). */
export function cameFromSenate(authors: readonly { nome: string }[]): boolean {
  return authors.some((a) => /^Senado Federal\b/i.test(a.nome));
}
