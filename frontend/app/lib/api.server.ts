import { data } from "react-router";
import { config } from "./config.server";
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

export function obter<T>(request: Request, caminho: string, parametros?: Parametros): Promise<T> {
  return ler<T>(chamar(request, caminho, parametros));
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
 *
 * A promise é compartilhada entre visitantes, então não usa o sinal de nenhum request: se quem pediu
 * primeiro sair da página, a consulta continua para os outros que esperam por ela.
 *
 * Teto de MAXIMO_ENTRADAS: parte das chaves vem de ids da URL (imagens de prévia, feeds, gráficos
 * incorporados), e sem teto o cache cresceria a cada id novo. Acima dele, saem as expiradas e, se ainda
 * faltar espaço, as mais antigas.
 */
const MAXIMO_ENTRADAS = 1000;
const cache = new Map<string, { expira: number; valor: Promise<unknown> }>();

export function obterComCache<T>(caminho: string, ttlSegundos: number, parametros?: Parametros): Promise<T> {
  const chave = caminho + "?" + montarQuery(parametros);
  const agora = Date.now();
  const atual = cache.get(chave);
  if (atual && atual.expira > agora) return atual.valor as Promise<T>;

  const valor = ler<T>(chamar(null, caminho, parametros));
  cache.delete(chave); // reinserida no fim: a ordem do Map é a da inserção, e as mais antigas saem primeiro
  cache.set(chave, { expira: agora + ttlSegundos * 1000, valor });
  if (cache.size > MAXIMO_ENTRADAS) liberarCache(agora);
  // Só remove a própria entrada: uma falha atrasada não pode apagar a consulta que já a substituiu.
  valor.catch(() => {
    if (cache.get(chave)?.valor === valor) cache.delete(chave);
  });
  return valor;
}

// ---------------------------------------------------------------- internos

function liberarCache(agora: number) {
  for (const [chave, entrada] of cache) if (entrada.expira <= agora) cache.delete(chave);
  for (const chave of cache.keys()) {
    if (cache.size <= MAXIMO_ENTRADAS) break;
    cache.delete(chave);
  }
}

async function ler<T>(chamada: Promise<Response>): Promise<T> {
  const resposta = await chamada;
  if (resposta.status === 200) return (await resposta.json()) as T;
  throw await erro(resposta);
}

/** Sem `request` (consultas compartilhadas do cache), só o timeout encerra a chamada. */
async function chamar(request: Request | null, caminho: string, parametros?: Parametros): Promise<Response> {
  const query = montarQuery(parametros);
  const url = `${BASE}${caminho}${query ? `?${query}` : ""}`;
  const headers: Record<string, string> = { Accept: "application/json" };
  // Com a credencial interna, o backend aplica o limite de requisições ao IP do visitante, e não ao IP deste
  // servidor (que seria um só balde para todos). Sem visitante (consultas compartilhadas), não há limite.
  if (config.interno) {
    headers["X-Nexo-Interno"] = config.interno.senha;
    const visitante = request ? ipDoVisitante(request) : "";
    if (visitante) headers["X-Nexo-Visitante"] = visitante;
  }

  try {
    return await fetch(url, {
      headers,
      signal: request ? AbortSignal.any([request.signal, AbortSignal.timeout(TIMEOUT_MS)]) : AbortSignal.timeout(TIMEOUT_MS),
    });
  } catch (e) {
    if (request?.signal.aborted) throw e;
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

/**
 * IP do visitante, lido do cabeçalho que o proxy reverso sobrescreve (NEXO_CABECALHO_IP). Sem proxy, o servidor
 * do React Router não expõe o IP da conexão, e o resultado é vazio. Cabeçalhos que o próprio navegador pode
 * enviar (como o primeiro IP do X-Forwarded-For) não são usados.
 */
export function ipDoVisitante(request: Request): string {
  if (!config.cabecalhoIp) return "";
  return (request.headers.get(config.cabecalhoIp) ?? "").trim().slice(0, 64);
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

/**
 * GET autenticado num endpoint /interno da API (credencial NEXO_INTERNO_*), como o índice do sitemap. Sem
 * credencial configurada, falha: quem chama responde 404.
 */
export async function obterInterno<T>(caminho: string, parametros?: Parametros): Promise<T> {
  if (!config.interno) throw new Error("NEXO_INTERNO_SENHA ausente");
  const { usuario, senha } = config.interno;
  const query = montarQuery(parametros);
  return ler<T>(
    fetch(`${BASE}${caminho}${query ? `?${query}` : ""}`, {
      headers: { Accept: "application/json", Authorization: `Basic ${Buffer.from(`${usuario}:${senha}`).toString("base64")}` },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    }),
  );
}

/**
 * POST JSON autenticado num endpoint /interno da API, devolvendo a resposta sem interpretar o status (as rotas de
 * conta tratam 400, 401 e 429 como respostas esperadas). Sem credencial configurada, falha.
 */
export async function postarInternoJson(caminho: string, corpo: unknown): Promise<Response> {
  if (!config.interno) throw new Error("NEXO_INTERNO_SENHA ausente");
  const { usuario, senha } = config.interno;
  return fetch(`${BASE}${caminho}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
      Authorization: `Basic ${Buffer.from(`${usuario}:${senha}`).toString("base64")}`,
    },
    body: JSON.stringify(corpo),
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
}

/** Credencial Basic de /admin (só o servidor do site a tem; o navegador nunca). */
function autorizacaoAdmin(): string {
  if (!config.painel) throw new Error("Painel desligado (NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA ausentes)");
  const { usuario, senha } = config.painel.admin;
  return `Basic ${Buffer.from(`${usuario}:${senha}`).toString("base64")}`;
}

/**
 * GET autenticado num endpoint /admin da API (credencial de admin), para o painel. O backend não expõe /admin
 * pelo proxy público; esta chamada sai do servidor do site pela rede interna.
 */
export async function obterAdmin<T>(caminho: string, parametros?: Parametros): Promise<T> {
  const query = montarQuery(parametros);
  return ler<T>(
    fetch(`${BASE}${caminho}${query ? `?${query}` : ""}`, {
      headers: { Accept: "application/json", Authorization: autorizacaoAdmin() },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    }),
  );
}

/**
 * Chamada autenticada (POST, DELETE…) num endpoint /admin da API, devolvendo a resposta sem interpretar o status
 * (o painel trata 202, 400 e 409 como respostas esperadas). As cargas entram numa fila: o backend responde na hora.
 */
export async function enviarAdmin(metodo: "POST" | "DELETE", caminho: string, parametros?: Parametros): Promise<Response> {
  const query = montarQuery(parametros);
  return fetch(`${BASE}${caminho}${query ? `?${query}` : ""}`, {
    method: metodo,
    headers: { Accept: "application/json", Authorization: autorizacaoAdmin() },
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
}

/**
 * POST autenticado num endpoint /interno da API (credencial NEXO_INTERNO_*). Curto e sem tratamento de erro:
 * quem chama decide se espera. Sem credencial configurada, não envia nada.
 */
export async function postarInterno(caminho: string, corpo: unknown): Promise<void> {
  if (!config.interno) return;
  const { usuario, senha } = config.interno;
  await fetch(`${BASE}${caminho}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Basic ${Buffer.from(`${usuario}:${senha}`).toString("base64")}`,
    },
    body: JSON.stringify(corpo),
    signal: AbortSignal.timeout(3000),
  });
}
