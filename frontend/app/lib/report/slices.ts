/*
 * Kinds of data slice that can go into an AI report (docs/spec-contas-ia-infra.md, 6.3) and the format of the key
 * that identifies them in the URL (?recorte=deputado:220593&recorte=gastos:2025). Used by the page and the data route.
 */

export type SliceKind = "deputado" | "gastos-deputado" | "comparacao" | "votacao" | "proposicao" | "partido" | "gastos";

export const SLICE_KINDS: readonly { kind: SliceKind; title: string; field: string; help: string; year?: boolean }[] = [
  { kind: "deputado", title: "Deputado: perfil e métricas", field: "Deputado", help: "" },
  { kind: "gastos-deputado", title: "Deputado: gastos da cota no ano", field: "Deputado", help: "", year: true },
  { kind: "comparacao", title: "Comparação de deputados", field: "Deputados", help: "De 2 a 4 deputados", year: true },
  { kind: "votacao", title: "Votação", field: "Identificador", help: "Como no endereço da página: 2422905-68" },
  { kind: "proposicao", title: "Proposição", field: "Identificador", help: "Como no endereço da página" },
  { kind: "partido", title: "Partido", field: "Partido", help: "" },
  { kind: "gastos", title: "Panorama dos gastos da cota", field: "", help: "", year: true },
];

/** Validated "tipo:alvo[:ano]" key, or null. alvo (target): an id (or comma-separated ids for a comparison). */
export function readKey(key: string): { kind: SliceKind; target: string; year: number | null } | null {
  const [kind, target = "", year] = key.split(":");
  const validYear = year && /^\d{4}$/.test(year) ? Number(year) : null;
  switch (kind) {
    case "deputado":
    case "gastos-deputado":
    case "partido":
      return /^[1-9]\d{0,9}$/.test(target) ? { kind: kind, target: target, year: validYear } : null;
    case "proposicao":
      return /^[1-9]\d{0,9}$/.test(target) ? { kind: kind, target: target, year: null } : null;
    case "votacao":
      return /^\d{1,10}-\d{1,6}$/.test(target) ? { kind: kind, target: target, year: null } : null;
    case "comparacao":
      return /^[1-9]\d{0,9}(,[1-9]\d{0,9}){1,3}$/.test(target) ? { kind: kind, target: target, year: validYear } : null;
    case "gastos":
      return { kind: kind, target: "", year: validYear };
    default:
      return null;
  }
}

export function buildKey(kind: SliceKind, target: string, year?: number | null): string {
  return `${kind}:${target}${year ? `:${year}` : ""}`;
}
