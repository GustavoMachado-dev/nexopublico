import { data } from "react-router";
import type { Problema } from "./problema";

/**
 * Cliente da API do backend, usado só nos loaders (no servidor). O navegador nunca fala direto com a
 * API: o endereço vem de NEXO_API_URL e não precisa de CORS.
 *
 * Erros viram respostas lançadas com `data(problema, { status })`, que o ErrorBoundary da rota mostra
 * (404, 400, 429 com Retry-After, 503 e API fora do ar).
 */

const BASE = (process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, "");
const TIMEOUT_MS = Number(process.env.NEXO_API_TIMEOUT_MS ?? 20_000);

type ValorParametro = string | number | boolean | null | undefined;
export type Parametros = URLSearchParams | Record<string, ValorParametro | ValorParametro[]>;

/** Resultado de um recurso que pode estar sendo carregado da Câmara (202 + Retry-After). */
export type TalvezCarregando<T> =
  | { carregando: false; dados: T }
  | { carregando: true; tentarEmSegundos: number; mensagem: string };

export async function obter<T>(request: Request, caminho: string, parametros?: Parametros): Promise<T> {
  const resposta = await chamar(request, caminho, parametros);
  if (resposta.status === 200) return (await resposta.json()) as T;
  throw await erro(resposta);
}

/** Como {@link obter}, mas devolve o 202 ("pedido à Câmara") em vez de tratá-lo como erro. */
export async function obterOuAguardar<T>(
  request: Request,
  caminho: string,
  parametros?: Parametros,
): Promise<TalvezCarregando<T>> {
  const resposta = await chamar(request, caminho, parametros);
  if (resposta.status === 200) return { carregando: false, dados: (await resposta.json()) as T };
  if (resposta.status === 202) {
    const problema = await lerProblema(resposta);
    return {
      carregando: true,
      tentarEmSegundos: segundos(resposta.headers.get("Retry-After"), 20),
      mensagem: problema.detail ?? "Pedimos este dado à Câmara. Ele aparece em instantes.",
    };
  }
  throw await erro(resposta);
}

/**
 * Dados que mudam pouco (referências, situação das cargas) ficam em memória por alguns minutos, para
 * não gastar o limite de requisições a cada página.
 */
const cache = new Map<string, { expira: number; valor: Promise<unknown> }>();

export function obterComCache<T>(
  request: Request,
  caminho: string,
  ttlSegundos: number,
  parametros?: Parametros,
): Promise<T> {
  const chave = caminho + "?" + montarQuery(parametros);
  const agora = Date.now();
  const atual = cache.get(chave);
  if (atual && atual.expira > agora) return atual.valor as Promise<T>;

  const valor = obter<T>(request, caminho, parametros);
  cache.set(chave, { expira: agora + ttlSegundos * 1000, valor });
  valor.catch(() => cache.delete(chave));
  return valor;
}

// ---------------------------------------------------------------- internos

async function chamar(request: Request, caminho: string, parametros?: Parametros): Promise<Response> {
  const query = montarQuery(parametros);
  const url = `${BASE}${caminho}${query ? `?${query}` : ""}`;
  const headers: Record<string, string> = { Accept: "application/json" };
  // Atrás de um proxy, repassa o IP do visitante para o limite de requisições por IP do backend.
  const encaminhado = request.headers.get("X-Forwarded-For");
  if (encaminhado) headers["X-Forwarded-For"] = encaminhado;

  try {
    return await fetch(url, {
      headers,
      signal: AbortSignal.any([request.signal, AbortSignal.timeout(TIMEOUT_MS)]),
    });
  } catch (e) {
    if (request.signal.aborted) throw e;
    console.error(`[api] falha ao chamar ${url}:`, e);
    const tempo = e instanceof DOMException && e.name === "TimeoutError";
    throw data<Problema>(
      {
        title: tempo ? "A consulta demorou demais" : "Dados indisponíveis",
        detail: tempo
          ? "O servidor de dados não respondeu a tempo. Tente de novo em instantes."
          : "Não foi possível falar com o servidor de dados. Tente de novo em instantes.",
        status: tempo ? 504 : 502,
      },
      { status: tempo ? 504 : 502 },
    );
  }
}

export function montarQuery(parametros?: Parametros): string {
  if (!parametros) return "";
  if (parametros instanceof URLSearchParams) return parametros.toString();
  const query = new URLSearchParams();
  for (const [chave, valor] of Object.entries(parametros)) {
    for (const v of Array.isArray(valor) ? valor : [valor]) {
      if (v != null && v !== "") query.append(chave, String(v));
    }
  }
  return query.toString();
}

async function erro(resposta: Response) {
  const problema = await lerProblema(resposta);
  const headers = new Headers();
  const retry = resposta.headers.get("Retry-After");
  if (retry) {
    headers.set("Retry-After", retry);
    problema.retryAfter = segundos(retry, 10);
  }
  if (resposta.status >= 500) console.error(`[api] ${resposta.status} em ${resposta.url}:`, problema);
  return data<Problema>(problema, { status: resposta.status, headers });
}

async function lerProblema(resposta: Response): Promise<Problema> {
  try {
    const corpo = (await resposta.json()) as Problema;
    return { ...corpo, status: resposta.status };
  } catch {
    return { status: resposta.status, title: resposta.statusText };
  }
}

function segundos(valor: string | null, padrao: number): number {
  const n = Number(valor);
  return Number.isFinite(n) && n > 0 ? n : padrao;
}
