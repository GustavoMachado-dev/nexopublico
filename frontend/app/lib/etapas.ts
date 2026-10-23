/**
 * Etapa do processo legislativo em que a proposição está, a partir da situação e do órgão atuais. Vale para os
 * tipos que podem virar norma e seguem o rito comum (PL, PLP, PEC, PDL). Situações que não indicam etapa
 * (arquivada, apensada, retirada...) devolvem null: a página mostra só a situação, sem linha do tempo.
 */

export type Etapa = { nome: string; estado: "concluida" | "atual" | "futura" };

type Fase = "apresentacao" | "comissoes" | "plenario" | "posPlenario" | "senado" | "sancao" | "norma";

const TIPOS = new Set(["PL", "PLP", "PEC", "PDL"]);

const APRESENTACAO = [
  /^Aguardando Despacho do Presidente/,
  /^Aguardando Encaminhamento$/,
  /^Aguardando Autorização do Despacho$/,
  /^Aguardando análise do Presidente da Câmara/,
  /^Aguardando Recebimento$/,
];
const COMISSOES = [
  /^Aguardando Parecer$/,
  /^Aguardando Designação/,
  /^Aguardando Análise de Parecer$/,
  /^Aguardando Vistas$/,
  /^Aguardando (Criação|Constituição) de Comissão Temporária$/,
];
const PLENARIO = [/^Aguardando Redação Final$/, /^Aguardando Envio à Redação Final$/];
const POS_PLENARIO = [/^Aguardando Autógrafos na Mesa$/];
const SENADO = [/^Aguardando Apreciação pelo Senado Federal$/, /^Aguardando Envio ao Senado Federal$/];
const SANCAO = [/^Aguardando Sanção$/, /^Aguardando Envio ao Executivo$/];

const casa = (situacao: string, padroes: RegExp[]) => padroes.some((p) => p.test(situacao));

function fase(situacao: string, orgao: string | null): Fase | null {
  if (situacao === "Transformado em Norma Jurídica") return "norma";
  if (casa(situacao, SANCAO)) return "sancao";
  if (casa(situacao, SENADO)) return "senado";
  if (casa(situacao, POS_PLENARIO)) return "posPlenario";
  if (casa(situacao, PLENARIO)) return "plenario";
  if (situacao === "Pronta para Pauta" || situacao === "Aguardando Deliberação") return orgao === "PLEN" ? "plenario" : "comissoes";
  if (casa(situacao, COMISSOES)) return "comissoes";
  if (casa(situacao, APRESENTACAO)) return "apresentacao";
  return null;
}

/**
 * @param siglaTipo   PL, PLP, PEC...
 * @param situacao    Situação atual, como vem da Câmara.
 * @param orgao       Sigla do órgão atual (PLEN, CCJC...).
 * @param doSenado    A proposição veio do Senado (a Câmara é a casa revisora).
 */
export function etapasDaProposicao(siglaTipo: string, situacao: string | null, orgao: string | null, doSenado: boolean): Etapa[] | null {
  if (!TIPOS.has(siglaTipo) || !situacao) return null;
  const f = fase(situacao.trim(), orgao);
  if (f == null) return null;
  // A volta ao Senado de um projeto que veio de lá (emendas da Câmara) não cabe nesta linha: sem linha do tempo.
  if (doSenado && f === "senado") return null;

  const final = siglaTipo === "PEC" ? "Promulgação" : "Sanção";
  const nomes = doSenado
    ? ["Senado (origem)", "Chegada à Câmara", "Comissões", "Plenário", final]
    : ["Apresentação", "Comissões", "Plenário", "Senado", final];
  // Índice da etapa atual em cada sequência; "norma" conclui todas.
  const indice: Record<Fase, number> = doSenado
    ? { apresentacao: 1, comissoes: 2, plenario: 3, posPlenario: 4, senado: -1, sancao: 4, norma: 5 }
    : { apresentacao: 0, comissoes: 1, plenario: 2, posPlenario: 3, senado: 3, sancao: 4, norma: 5 };
  const atual = indice[f];
  return nomes.map((nome, i) => ({ nome, estado: i < atual ? "concluida" : i === atual ? "atual" : "futura" }));
}

/** O primeiro autor é o Senado Federal (ex.: "Senado Federal - Rogério Carvalho"). */
export function veioDoSenado(autores: readonly { nome: string }[]): boolean {
  return autores.some((a) => /^Senado Federal\b/i.test(a.nome));
}
