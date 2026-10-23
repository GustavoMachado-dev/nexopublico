/*
 * Tipos de recorte que podem ir para um relatório com IA (docs/spec-contas-ia-infra.md, 6.3) e o formato da chave
 * que os identifica na URL (?recorte=deputado:220593&recorte=gastos:2025). Usado pela página e pela rota de dados.
 */

export type TipoRecorte = "deputado" | "gastos-deputado" | "comparacao" | "votacao" | "proposicao" | "partido" | "gastos";

export const TIPOS_RECORTE: readonly { tipo: TipoRecorte; titulo: string; campo: string; ajuda: string; ano?: boolean }[] = [
  { tipo: "deputado", titulo: "Deputado: perfil e métricas", campo: "Deputado", ajuda: "" },
  { tipo: "gastos-deputado", titulo: "Deputado: gastos da cota no ano", campo: "Deputado", ajuda: "", ano: true },
  { tipo: "comparacao", titulo: "Comparação de deputados", campo: "Deputados", ajuda: "De 2 a 4 deputados", ano: true },
  { tipo: "votacao", titulo: "Votação", campo: "Identificador", ajuda: "Como no endereço da página: 2422905-68" },
  { tipo: "proposicao", titulo: "Proposição", campo: "Identificador", ajuda: "Como no endereço da página" },
  { tipo: "partido", titulo: "Partido", campo: "Partido", ajuda: "" },
  { tipo: "gastos", titulo: "Panorama dos gastos da cota", campo: "", ajuda: "", ano: true },
];

/** Chave "tipo:alvo[:ano]" validada, ou null. alvo: id (ou ids separados por vírgula na comparação). */
export function lerChave(chave: string): { tipo: TipoRecorte; alvo: string; ano: number | null } | null {
  const [tipo, alvo = "", ano] = chave.split(":");
  const anoValido = ano && /^\d{4}$/.test(ano) ? Number(ano) : null;
  switch (tipo) {
    case "deputado":
    case "gastos-deputado":
    case "partido":
      return /^[1-9]\d{0,9}$/.test(alvo) ? { tipo, alvo, ano: anoValido } : null;
    case "proposicao":
      return /^[1-9]\d{0,9}$/.test(alvo) ? { tipo, alvo, ano: null } : null;
    case "votacao":
      return /^\d{1,10}-\d{1,6}$/.test(alvo) ? { tipo, alvo, ano: null } : null;
    case "comparacao":
      return /^[1-9]\d{0,9}(,[1-9]\d{0,9}){1,3}$/.test(alvo) ? { tipo, alvo, ano: anoValido } : null;
    case "gastos":
      return { tipo, alvo: "", ano: anoValido };
    default:
      return null;
  }
}

export function montarChave(tipo: TipoRecorte, alvo: string, ano?: number | null): string {
  return `${tipo}:${alvo}${ano ? `:${ano}` : ""}`;
}
