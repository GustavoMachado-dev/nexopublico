import { isRouteErrorResponse } from "react-router";

/** Corpo Problem Details (RFC 9457) devolvido pela API, com as extensões que ela usa. */
export type Problema = {
  title?: string;
  status?: number;
  detail?: string;
  erros?: { campo: string; valor?: string; mensagem: string }[];
  /** Segundos do cabeçalho Retry-After (429, 503). */
  retryAfter?: number;
  /**
   * Qual limite deu o 429: "paginas" (servidor do site), "requisicoes" (API) ou "cota" (pedidos de um caso de uso,
   * como proposições pedidas à Câmara por hora). Os três são contados por endereço IP.
   */
  limite?: "paginas" | "requisicoes" | "cota";
};

export type ErroDescrito = {
  status: number;
  titulo: string;
  detalhe: string;
  erros: { campo: string; valor?: string; mensagem: string }[];
  tentarEmSegundos?: number;
  /** Observação mostrada abaixo do detalhe, em texto menor. */
  nota?: string;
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
          detalhe: p.detail ?? "Esta página não existe ou o item não está nesta base.",
        };
      case 400:
        return {
          ...base,
          titulo: "Filtros inválidos",
          detalhe: "Algum filtro tem um valor que a busca não aceita. Corrija ou limpe os filtros.",
        };
      case 429:
        // A cota tem texto próprio, da API. Os limites de páginas e de requisições ao site têm um texto só: uma
        // página conta nos dois (uma página e uma ou mais requisições à API), e o visitante não precisa saber qual
        // deles recusou.
        return {
          ...base,
          ...(p.limite === "cota"
            ? { titulo: "Limite de pedidos atingido", detalhe: p.detail ?? "Tente de novo mais tarde." }
            : {
                titulo: "Limite de acessos atingido",
                detalhe:
                  "O site limita quantas páginas cada endereço IP pode abrir por minuto e quantas consultas essas páginas " +
                  "fazem aos dados. Este endereço passou de um desses limites. O acesso volta ao fim da contagem abaixo.",
              }),
          nota:
            "O limite é contado por endereço IP, não por pessoa. Redes móveis, universidades, empresas e redes Wi-Fi " +
            "públicas costumam usar um mesmo IP para várias pessoas; nesse caso, o limite vale para todas juntas.",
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
