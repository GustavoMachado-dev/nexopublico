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

export type DescribedError = {
  status: number;
  titulo: string;
  detalhe: string;
  erros: { campo: string; valor?: string; mensagem: string }[];
  tentarEmSegundos?: number;
  /** Note shown below the detail, in smaller text. */
  nota?: string;
  /** Too many requests: the UI shows a specific notice, without an error tone. */
  limite: boolean;
};

/** Translates whatever reached the ErrorBoundary into a message for the visitor. */
export function describeError(error: unknown): DescribedError {
  if (isRouteErrorResponse(error)) {
    const p = (typeof error.data === "object" && error.data ? error.data : {}) as Problem;
    const base = {
      status: error.status,
      erros: p.erros ?? [],
      tentarEmSegundos: p.retryAfter,
      limite: error.status === 429,
    };
    switch (error.status) {
      case 404:
        return {
          ...base,
          titulo: "Não encontrado",
          detalhe: p.detail ?? "Esta página não existe ou o item não está nesta base.",
        };
      case 400:
        return {
          ...base,
          titulo: "Filtros inválidos",
          detalhe: "Algum filtro tem um valor que a busca não aceita. Corrija ou limpe os filtros.",
        };
      case 429:
        // The quota has its own text, from the API. The page and request limits share a single text: one page
        // counts toward both (one page and one or more API requests), and the visitor does not need to know which
        // of them refused.
        return {
          ...base,
          ...(p.limite === "cota"
            ? { titulo: "Limite de pedidos atingido", detalhe: p.detail ?? "Tente de novo mais tarde." }
            : {
                titulo: "Muitas requisições",
                detalhe: "Aguarde alguns instantes e tente novamente.",
              }),
        };
      case 503:
        return {
          ...base,
          titulo: p.title ?? "Consulta excedeu o tempo",
          detalhe: p.detail ?? "A consulta demorou demais. Tente de novo ou use filtros mais específicos.",
        };
      default:
        return {
          ...base,
          titulo: p.title ?? "Algo deu errado",
          detalhe: p.detail ?? "Não conseguimos carregar esta página. Tente de novo em instantes.",
        };
    }
  }
  return {
    status: 500,
    titulo: "Algo deu errado",
    detalhe:
      import.meta.env.DEV && error instanceof Error
        ? error.message
        : "Não conseguimos carregar esta página. Tente de novo em instantes.",
    erros: [],
    limite: false,
  };
}
