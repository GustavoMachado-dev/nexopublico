import { data } from "react-router";

/**
 * Estado na URL: todo filtro, ordenação e página fica nos parâmetros de busca, para o link poder ser
 * copiado e compartilhado.
 */

export type Changes = Record<string, string | number | boolean | null | undefined | (string | number)[]>;

/**
 * Aplica as mudanças sobre os parâmetros atuais e devolve o novo "?a=1&b=2" (ou "" se não sobrar nada).
 * Valor vazio ou nulo remove o parâmetro. Qualquer mudança que não seja de página volta para a página 1.
 */
export function withParameters(current: URLSearchParams, changes: Changes): string {
  const newValue = new URLSearchParams(current);
  for (const [key, value] of Object.entries(changes)) {
    newValue.delete(key);
    for (const v of Array.isArray(value) ? value : [value]) {
      if (v != null && v !== "" && v !== false) newValue.append(key, String(v));
    }
  }
  if (!("pagina" in changes)) newValue.delete("pagina");
  const text = newValue.toString();
  return text ? `?${text}` : "";
}

/** Só os parâmetros que a API aceita naquele endpoint (repetidos, como tipo=PL&tipo=PEC, são mantidos). */
export function select(parameters: URLSearchParams, keys: readonly string[]): URLSearchParams {
  const output = new URLSearchParams();
  for (const key of keys) {
    for (const value of parameters.getAll(key)) {
      if (value.trim() !== "") output.append(key, value.trim());
    }
  }
  return output;
}

/**
 * Caminho e busca da página pedida, iguais na carga do documento e na navegação pelo cliente. Na navegação, o
 * loader recebe "/conta/perfil.data?_routes=..." (e "/_root.data" para "/"): sem isto, comparações com o caminho
 * falham e um redirecionamento para a própria página não termina.
 */
export function pageAddress(request: Request): { caminho: string; busca: string } {
  const url = new URL(request.url);
  const path = url.pathname === "/_root.data" ? "/" : url.pathname.replace(/\.data$/, "");
  url.searchParams.delete("_routes");
  return { caminho: path, busca: url.search };
}

/** Inteiro positivo do parâmetro, ou undefined se ausente ou inválido. */
export function integer(value: string | null | undefined): number | undefined {
  if (value == null || value.trim() === "") return undefined;
  const n = Number(value);
  return Number.isInteger(n) && n > 0 ? n : undefined;
}

/** Id numérico de um parâmetro de rota; 404 se não for um número. */
export function routeId(value: string | undefined): number {
  const n = integer(value);
  if (n === undefined) throw data({ title: "Não encontrado" }, { status: 404 });
  return n;
}

/**
 * Endereço externo vindo dos dados (Câmara), só se for http ou https; senão, undefined e o link não aparece.
 * O React bloqueia `javascript:`, mas não `data:` nem outros esquemas.
 */
export function externalLink(value: string | null | undefined): string | undefined {
  if (!value) return undefined;
  try {
    const url = new URL(value);
    return url.protocol === "http:" || url.protocol === "https:" ? url.href : undefined;
  } catch {
    return undefined;
  }
}
