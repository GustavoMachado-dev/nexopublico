/**
 * Problem Details (RFC 9457) as the API returns them, and their translation into messages for the visitor.
 *
 * @module ~/lib/problem
 * @layer shared
 */
import { isRouteErrorResponse } from "react-router";

/** Problem Details body (RFC 9457) returned by the API, with the extensions it uses. */
export type Problem = {
  title?: string;
  status?: number;
  detail?: string;
  erros?: { campo: string; valor?: string; mensagem: string }[];
  /** Seconds from the Retry-After header (429, 503). */
  retryAfter?: number;
  /**
   * Which limit caused the 429: "paginas" (site server), "requisicoes" (API) or "cota" (requests for a use case,
   * such as proposals requested from the Chamber per hour). All three are counted per IP address.
   */
  limite?: "paginas" | "requisicoes" | "cota";
};

/** An error translated for the visitor: status, title, detail, field errors and the wait before retrying. */
export type DescribedError = {
  status: number;
  title: string;
  detail: string;
  errors: { campo: string; valor?: string; mensagem: string }[];
  retryInSeconds?: number;
  /** Note shown below the detail, in smaller text. */
  note?: string;
  /** Too many requests: the UI shows a specific notice, without an error tone. */
  rateLimited: boolean;
};

/** Translates whatever reached the ErrorBoundary into a message for the visitor. */
export function describeError(error: unknown): DescribedError {
  if (isRouteErrorResponse(error)) {
    const p = (typeof error.data === "object" && error.data ? error.data : {}) as Problem;
    const base = {
      status: error.status,
      errors: p.erros ?? [],
      retryInSeconds: p.retryAfter,
      rateLimited: error.status === 429,
    };
    switch (error.status) {
      case 404:
        return {
          ...base,
          title: "Não encontrado",
          detail: p.detail ?? "Esta página não existe ou o item não está nesta base.",
        };
      case 400:
        return {
          ...base,
          title: "Filtros inválidos",
          detail: "Algum filtro tem um valor que a busca não aceita. Corrija ou limpe os filtros.",
        };
      case 429:
        // The quota has its own text, from the API. The page and request limits share a single text: one page
        // counts toward both (one page and one or more API requests), and the visitor does not need to know which
        // of them refused.
        return {
          ...base,
          ...(p.limite === "cota"
            ? { title: "Limite de pedidos atingido", detail: p.detail ?? "Tente de novo mais tarde." }
            : {
                title: "Muitas requisições",
                detail: "Aguarde alguns instantes e tente novamente.",
              }),
        };
      case 503:
        return {
          ...base,
          title: p.title ?? "Consulta excedeu o tempo",
          detail: p.detail ?? "A consulta demorou demais. Tente de novo ou use filtros mais específicos.",
        };
      default:
        return {
          ...base,
          title: p.title ?? "Algo deu errado",
          detail: p.detail ?? "Não conseguimos carregar esta página. Tente de novo em instantes.",
        };
    }
  }
  return {
    status: 500,
    title: "Algo deu errado",
    detail: import.meta.env.DEV && error instanceof Error ? error.message : "Não conseguimos carregar esta página. Tente de novo em instantes.",
    errors: [],
    rateLimited: false,
  };
}
