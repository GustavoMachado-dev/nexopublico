import { data } from "react-router";
import { config } from "./config.server";
import type { Problem } from "./problema";

/**
 * Cliente da API do backend, usado só nos loaders (no servidor). O navegador nunca fala direto com a
 * API: o endereço vem de NEXO_API_URL e não precisa de CORS.
 *
 * Erros viram respostas lançadas com `data(problema, { status })`, que o ErrorBoundary da rota mostra
 * (404, 400, 429 com Retry-After, 503 e API fora do ar).
 */

const BASE = (process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, "");
const TIMEOUT_MS = Number(process.env.NEXO_API_TIMEOUT_MS ?? 20_000);

type ParameterValue = string | number | boolean | null | undefined;
export type Parameters = URLSearchParams | Record<string, ParameterValue | ParameterValue[]>;

/** Resultado de um recurso que pode estar sendo carregado da Câmara (202 + Retry-After). */
export type MaybeLoading<T> =
  | { carregando: false; dados: T }
  | { carregando: true; tentarEmSegundos: number; mensagem: string };

export function get<T>(request: Request, path: string, parameters?: Parameters): Promise<T> {
  return read<T>(call(request, path, parameters));
}

/** Como {@link get}, mas devolve o 202 ("pedido à Câmara") em vez de tratá-lo como erro. */
export async function getOrAwait<T>(
  request: Request,
  path: string,
  parameters?: Parameters,
): Promise<MaybeLoading<T>> {
  const reply = await call(request, path, parameters);
  if (reply.status === 200) return { carregando: false, dados: (await reply.json()) as T };
  if (reply.status === 202) {
    const problem = await readProblem(reply);
    return {
      carregando: true,
      tentarEmSegundos: seconds(reply.headers.get("Retry-After"), 20),
      mensagem: problem.detail ?? "Pedimos este dado à Câmara. Ele aparece em instantes.",
    };
  }
  throw await error(reply);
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
const MAX_ENTRIES = 1000;
const cache = new Map<string, { expira: number; valor: Promise<unknown> }>();

export function getWithCache<T>(path: string, ttlSeconds: number, parameters?: Parameters): Promise<T> {
  const key = path + "?" + buildQuery(parameters);
  const now = Date.now();
  const current = cache.get(key);
  if (current && current.expira > now) return current.valor as Promise<T>;

  const value = read<T>(call(null, path, parameters));
  cache.delete(key); // reinserida no fim: a ordem do Map é a da inserção, e as mais antigas saem primeiro
  cache.set(key, { expira: now + ttlSeconds * 1000, valor: value });
  if (cache.size > MAX_ENTRIES) releaseCache(now);
  // Só remove a própria entrada: uma falha atrasada não pode apagar a consulta que já a substituiu.
  value.catch(() => {
    if (cache.get(key)?.valor === value) cache.delete(key);
  });
  return value;
}

// ---------------------------------------------------------------- internos

function releaseCache(now: number) {
  for (const [key, entry] of cache) if (entry.expira <= now) cache.delete(key);
  for (const key of cache.keys()) {
    if (cache.size <= MAX_ENTRIES) break;
    cache.delete(key);
  }
}

async function read<T>(call: Promise<Response>): Promise<T> {
  const reply = await call;
  if (reply.status === 200) return (await reply.json()) as T;
  throw await error(reply);
}

/** Sem `request` (consultas compartilhadas do cache), só o timeout encerra a chamada. */
async function call(request: Request | null, path: string, parameters?: Parameters): Promise<Response> {
  const query = buildQuery(parameters);
  const url = `${BASE}${path}${query ? `?${query}` : ""}`;
  const headers: Record<string, string> = { Accept: "application/json" };
  // Com a credencial interna, o backend aplica o limite de requisições ao IP do visitante, e não ao IP deste
  // servidor (que seria um só balde para todos). Sem visitante (consultas compartilhadas), não há limite.
  if (config.interno) {
    headers["X-Nexo-Interno"] = config.interno.senha;
    const visitor = request ? visitorIp(request) : "";
    if (visitor) headers["X-Nexo-Visitante"] = visitor;
  }

  try {
    return await fetch(url, {
      headers,
      signal: request ? AbortSignal.any([request.signal, AbortSignal.timeout(TIMEOUT_MS)]) : AbortSignal.timeout(TIMEOUT_MS),
    });
  } catch (e) {
    if (request?.signal.aborted) throw e;
    console.error(`[api] falha ao chamar ${url}:`, e);
    const time = e instanceof DOMException && e.name === "TimeoutError";
    throw data<Problem>(
      {
        title: time ? "A consulta demorou demais" : "Dados indisponíveis",
        detail: time
          ? "O servidor de dados não respondeu a tempo. Tente de novo em instantes."
          : "Não foi possível falar com o servidor de dados. Tente de novo em instantes.",
        status: time ? 504 : 502,
      },
      { status: time ? 504 : 502 },
    );
  }
}

/**
 * IP do visitante, lido do cabeçalho que o proxy reverso sobrescreve (NEXO_CABECALHO_IP). Sem proxy, o servidor
 * do React Router não expõe o IP da conexão, e o resultado é vazio. Cabeçalhos que o próprio navegador pode
 * enviar (como o primeiro IP do X-Forwarded-For) não são usados.
 */
export function visitorIp(request: Request): string {
  if (!config.cabecalhoIp) return "";
  return (request.headers.get(config.cabecalhoIp) ?? "").trim().slice(0, 64);
}

export function buildQuery(parameters?: Parameters): string {
  if (!parameters) return "";
  if (parameters instanceof URLSearchParams) return parameters.toString();
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(parameters)) {
    for (const v of Array.isArray(value) ? value : [value]) {
      if (v != null && v !== "") query.append(key, String(v));
    }
  }
  return query.toString();
}

async function error(reply: Response) {
  const problem = await readProblem(reply);
  const headers = new Headers();
  const retry = reply.headers.get("Retry-After");
  if (retry) {
    headers.set("Retry-After", retry);
    problem.retryAfter = seconds(retry, 10);
  }
  if (reply.status >= 500) console.error(`[api] ${reply.status} em ${reply.url}:`, problem);
  return data<Problem>(problem, { status: reply.status, headers });
}

async function readProblem(reply: Response): Promise<Problem> {
  try {
    const body = (await reply.json()) as Problem;
    return { ...body, status: reply.status };
  } catch {
    return { status: reply.status, title: reply.statusText };
  }
}

function seconds(value: string | null, defaults: number): number {
  const n = Number(value);
  return Number.isFinite(n) && n > 0 ? n : defaults;
}

/**
 * GET autenticado num endpoint /interno da API (credencial NEXO_INTERNO_*), como o índice do sitemap. Sem
 * credencial configurada, falha: quem chama responde 404.
 */
export async function getInternal<T>(path: string, parameters?: Parameters): Promise<T> {
  if (!config.interno) throw new Error("NEXO_INTERNO_SENHA ausente");
  const { usuario: user, senha: password } = config.interno;
  const query = buildQuery(parameters);
  return read<T>(
    fetch(`${BASE}${path}${query ? `?${query}` : ""}`, {
      headers: { Accept: "application/json", Authorization: `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}` },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    }),
  );
}

/**
 * POST JSON autenticado num endpoint /interno da API, devolvendo a resposta sem interpretar o status (as rotas de
 * conta tratam 400, 401 e 429 como respostas esperadas). Sem credencial configurada, falha.
 */
export async function postInternalJson(path: string, body: unknown): Promise<Response> {
  if (!config.interno) throw new Error("NEXO_INTERNO_SENHA ausente");
  const { usuario: user, senha: password } = config.interno;
  return fetch(`${BASE}${path}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
      Authorization: `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}`,
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
}

/** Credencial Basic de /admin (só o servidor do site a tem; o navegador nunca). */
function adminAuthorization(): string {
  if (!config.painel) throw new Error("Painel desligado (NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA ausentes)");
  const { usuario: user, senha: password } = config.painel.admin;
  return `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}`;
}

/**
 * GET autenticado num endpoint /admin da API (credencial de admin), para o painel. O backend não expõe /admin
 * pelo proxy público; esta chamada sai do servidor do site pela rede interna.
 */
export async function getAdmin<T>(path: string, parameters?: Parameters): Promise<T> {
  const query = buildQuery(parameters);
  return read<T>(
    fetch(`${BASE}${path}${query ? `?${query}` : ""}`, {
      headers: { Accept: "application/json", Authorization: adminAuthorization() },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    }),
  );
}

/**
 * Chamada autenticada (POST, DELETE…) num endpoint /admin da API, devolvendo a resposta sem interpretar o status
 * (o painel trata 202, 400 e 409 como respostas esperadas). As cargas entram numa fila: o backend responde na hora.
 */
export async function sendAdmin(method: "POST" | "DELETE", path: string, parameters?: Parameters): Promise<Response> {
  const query = buildQuery(parameters);
  return fetch(`${BASE}${path}${query ? `?${query}` : ""}`, {
    method: method,
    headers: { Accept: "application/json", Authorization: adminAuthorization() },
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
}

/**
 * POST autenticado num endpoint /interno da API (credencial NEXO_INTERNO_*). Curto e sem tratamento de erro:
 * quem chama decide se espera. Sem credencial configurada, não envia nada.
 */
export async function postInternal(path: string, body: unknown): Promise<void> {
  if (!config.interno) return;
  const { usuario: user, senha: password } = config.interno;
  await fetch(`${BASE}${path}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Basic ${Buffer.from(`${user}:${password}`).toString("base64")}`,
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(3000),
  });
}
