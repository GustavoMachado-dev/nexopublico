import { isRouteErrorResponse } from "react-router";

/** Corpo Problem Details (RFC 9457) devolvido pela API, com as extensões que ela usa. */
export type Problema = {
  title?: string;
  status?: number;
  detail?: string;
  erros?: { campo: string; valor?: string; mensagem: string }[];
  /** Segundos do cabeçalho Retry-After (429, 503). */
  retryAfter?: number;
};

export type ErroDescrito = {
  status: number;
  titulo: string;
  detalhe: string;
  erros: { campo: string; valor?: string; mensagem: string }[];
  tentarEmSegundos?: number;
  /** Muitas requisições: a interface mostra um aviso específico, sem tom de erro. */
  limite: boolean;
};

/** Traduz o que chegou no ErrorBoundary em uma mensagem para o visitante. */
export function descreverErro(error: unknown): ErroDescrito {
  if (isRouteErrorResponse(error)) {
    const p = (typeof error.data === "object" && error.data ? error.data : {}) as Problema;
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
          detalhe: p.detail ?? "Esta página não existe ou o item não está na nossa base.",
        };
      case 400:
        return {
          ...base,
          titulo: "Filtros inválidos",
          detalhe: "Algum filtro tem um valor que a busca não aceita. Corrija ou limpe os filtros.",
        };
      case 429:
        return {
          ...base,
          titulo: "Muitas pesquisas em pouco tempo",
          detalhe: `Aguarde ${p.retryAfter ?? "alguns"} segundos e tente de novo.`,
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
