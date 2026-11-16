/*
 * Kinds of data slice that can go into an AI report (docs/spec-contas-ia-infra.md, 6.3) and the format of the key
 * that identifies them in the URL (?recorte=deputado:220593&recorte=gastos:2025). Used by the page and the data route.
 */

export type SliceKind = "deputado" | "gastos-deputado" | "comparacao" | "votacao" | "proposicao" | "partido" | "gastos";

export const SLICE_KINDS: readonly { tipo: SliceKind; titulo: string; campo: string; ajuda: string; ano?: boolean }[] = [
  { tipo: "deputado", titulo: "Deputado: perfil e métricas", campo: "Deputado", ajuda: "" },
  { tipo: "gastos-deputado", titulo: "Deputado: gastos da cota no ano", campo: "Deputado", ajuda: "", ano: true },
  { tipo: "comparacao", titulo: "Comparação de deputados", campo: "Deputados", ajuda: "De 2 a 4 deputados", ano: true },
  { tipo: "votacao", titulo: "Votação", campo: "Identificador", ajuda: "Como no endereço da página: 2422905-68" },
  { tipo: "proposicao", titulo: "Proposição", campo: "Identificador", ajuda: "Como no endereço da página" },
  { tipo: "partido", titulo: "Partido", campo: "Partido", ajuda: "" },
  { tipo: "gastos", titulo: "Panorama dos gastos da cota", campo: "", ajuda: "", ano: true },
];

/** Validated "tipo:alvo[:ano]" key, or null. alvo (target): an id (or comma-separated ids for a comparison). */
export function readKey(key: string): { tipo: SliceKind; alvo: string; ano: number | null } | null {
  const [kind, target = "", year] = key.split(":");
  const validYear = year && /^\d{4}$/.test(year) ? Number(year) : null;
  switch (kind) {
    case "deputado":
    case "gastos-deputado":
    case "partido":
      return /^[1-9]\d{0,9}$/.test(target) ? { tipo: kind, alvo: target, ano: validYear } : null;
    case "proposicao":
      return /^[1-9]\d{0,9}$/.test(target) ? { tipo: kind, alvo: target, ano: null } : null;
    case "votacao":
      return /^\d{1,10}-\d{1,6}$/.test(target) ? { tipo: kind, alvo: target, ano: null } : null;
    case "comparacao":
      return /^[1-9]\d{0,9}(,[1-9]\d{0,9}){1,3}$/.test(target) ? { tipo: kind, alvo: target, ano: validYear } : null;
    case "gastos":
      return { tipo: kind, alvo: "", ano: validYear };
    default:
      return null;
  }
}

export function buildKey(kind: SliceKind, target: string, year?: number | null): string {
  return `${kind}:${target}${year ? `:${year}` : ""}`;
}
