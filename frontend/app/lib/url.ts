import { data } from "react-router";

/**
 * Estado na URL: todo filtro, ordenação e página fica nos parâmetros de busca, para o link poder ser
 * copiado e compartilhado.
 */

export type Mudancas = Record<string, string | number | boolean | null | undefined | (string | number)[]>;

/**
 * Aplica as mudanças sobre os parâmetros atuais e devolve o novo "?a=1&b=2" (ou "" se não sobrar nada).
 * Valor vazio ou nulo remove o parâmetro. Qualquer mudança que não seja de página volta para a página 1.
 */
export function comParametros(atual: URLSearchParams, mudancas: Mudancas): string {
  const novo = new URLSearchParams(atual);
  for (const [chave, valor] of Object.entries(mudancas)) {
    novo.delete(chave);
    for (const v of Array.isArray(valor) ? valor : [valor]) {
      if (v != null && v !== "" && v !== false) novo.append(chave, String(v));
    }
  }
  if (!("pagina" in mudancas)) novo.delete("pagina");
  const texto = novo.toString();
  return texto ? `?${texto}` : "";
}

/** Só os parâmetros que a API aceita naquele endpoint (repetidos, como tipo=PL&tipo=PEC, são mantidos). */
export function selecionar(parametros: URLSearchParams, chaves: readonly string[]): URLSearchParams {
  const saida = new URLSearchParams();
  for (const chave of chaves) {
    for (const valor of parametros.getAll(chave)) {
      if (valor.trim() !== "") saida.append(chave, valor.trim());
    }
  }
  return saida;
}

/**
 * Caminho e busca da página pedida, iguais na carga do documento e na navegação pelo cliente. Na navegação, o
 * loader recebe "/conta/perfil.data?_routes=..." (e "/_root.data" para "/"): sem isto, comparações com o caminho
 * falham e um redirecionamento para a própria página não termina.
 */
export function enderecoDaPagina(request: Request): { caminho: string; busca: string } {
  const url = new URL(request.url);
  const caminho = url.pathname === "/_root.data" ? "/" : url.pathname.replace(/\.data$/, "");
  url.searchParams.delete("_routes");
  return { caminho, busca: url.search };
}

/** Inteiro positivo do parâmetro, ou undefined se ausente ou inválido. */
export function inteiro(valor: string | null | undefined): number | undefined {
  if (valor == null || valor.trim() === "") return undefined;
  const n = Number(valor);
  return Number.isInteger(n) && n > 0 ? n : undefined;
}

/** Id numérico de um parâmetro de rota; 404 se não for um número. */
export function idDaRota(valor: string | undefined): number {
  const n = inteiro(valor);
  if (n === undefined) throw data({ title: "Não encontrado" }, { status: 404 });
  return n;
}

/**
 * Endereço externo vindo dos dados (Câmara), só se for http ou https; senão, undefined e o link não aparece.
 * O React bloqueia `javascript:`, mas não `data:` nem outros esquemas.
 */
export function linkExterno(valor: string | null | undefined): string | undefined {
  if (!valor) return undefined;
  try {
    const url = new URL(valor);
    return url.protocol === "http:" || url.protocol === "https:" ? url.href : undefined;
  } catch {
    return undefined;
  }
}
