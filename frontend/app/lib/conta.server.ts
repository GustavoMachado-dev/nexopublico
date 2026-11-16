import { data, redirect } from "react-router";
import { visitorIp, postInternalJson } from "./api.server";
import { config } from "./config.server";
import type { Problem } from "./problema";
import { pageAddress } from "./url";
import type { Following, FollowTargetType, AccountUser } from "~/types/conta";

/*
 * Sessão de conta no servidor do site (docs/spec-contas-ia-infra.md, 2.3). O navegador só tem o cookie
 * __Host-nexo_sessao (HttpOnly, Secure, SameSite=Lax); o token vai para o backend em cada chamada e nunca aparece
 * na página. Quem não tem conta não recebe cookie nenhum.
 *
 * POST: toda action de conta confere a origem (Origin, ou Referer na falta dele) contra NEXO_SITE_URL, além do
 * SameSite=Lax do cookie (proteção contra CSRF).
 */

export const SESSION_COOKIE = "__Host-nexo_sessao";

/** Token da sessão no cookie, ou null. */
export function sessionToken(request: Request): string | null {
  const cookies = request.headers.get("Cookie") ?? "";
  for (const part of cookies.split(";")) {
    const [name, ...value] = part.trim().split("=");
    if (name === SESSION_COOKIE) {
      const token = value.join("=");
      return /^[A-Za-z0-9_-]{20,100}$/.test(token) ? token : null;
    }
  }
  return null;
}

/** Validade da sessão no backend (SessoesConta.VALIDADE), renovada a cada uso. */
const VALIDITY_SECONDS = 30 * 24 * 3600;

export function sessionCookie(token: string): string {
  return `${SESSION_COOKIE}=${token}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${VALIDITY_SECONDS}`;
}

export function clearedSessionCookie(): string {
  return `${SESSION_COOKIE}=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0`;
}

/** invalida: o backend recusou o token (401). Com o backend fora, usuario é null e invalida é false. */
type Query = { usuario: AccountUser | null; invalida: boolean };

const queries = new WeakMap<Request, Promise<Query>>();

function querySession(request: Request, token: string): Promise<Query> {
  let current = queries.get(request);
  if (!current) {
    current = callAccount<AccountUser>("/sessao", { sessao: token })
      .then((r): Query => (r.ok ? { usuario: r.dados, invalida: false } : { usuario: null, invalida: r.status === 401 }))
      .catch((): Query => ({ usuario: null, invalida: false }));
    queries.set(request, current);
  }
  return current;
}

/** Usuário da sessão do cookie (uma consulta ao backend por requisição), ou null. */
export async function requestUser(request: Request): Promise<AccountUser | null> {
  if (!config.contas) return null;
  const token = sessionToken(request);
  return token ? (await querySession(request, token)).usuario : null;
}

/**
 * Middleware do root. Com cookie de sessão, a resposta é pessoal: Cache-Control private, no-store (nenhum proxy
 * guarda uma página com o e-mail de alguém). Se a requisição consultou a sessão, renova o cookie (a validade no
 * backend também é renovada) ou o apaga quando o backend recusou o token. Uma action que já escreveu Set-Cookie
 * (entrar, sair) prevalece.
 */
export async function keepSession(request: Request, nextOne: () => Promise<Response>): Promise<Response> {
  const reply = await nextOne();
  if (!(request.headers.get("Cookie") ?? "").includes(`${SESSION_COOKIE}=`)) return reply;
  reply.headers.set("Cache-Control", "private, no-store");
  if (reply.headers.has("Set-Cookie")) return reply;
  const token = sessionToken(request);
  const query = token ? queries.get(request) : undefined;
  if (!token) reply.headers.append("Set-Cookie", clearedSessionCookie());
  else if (query) {
    const { usuario: user, invalida: invalid } = await query;
    if (user) reply.headers.append("Set-Cookie", sessionCookie(token));
    else if (invalid) reply.headers.append("Set-Cookie", clearedSessionCookie());
  }
  return reply;
}

const follows = new WeakMap<Request, Promise<Set<string> | null>>();

/**
 * Se a pessoa logada segue o item: true ou false; null sem sessão (o botão "Seguir" leva a /entrar). Uma consulta
 * ao backend por requisição, compartilhada pelos loaders da página.
 */
export async function isFollowing(request: Request, kind: FollowTargetType, target: string | number = ""): Promise<boolean | null> {
  if (!config.contas) return null;
  let current = follows.get(request);
  if (!current) {
    current = (async () => {
      const token = sessionToken(request);
      if (!token || !(await requestUser(request))) return null;
      const r = await callAccount<Following>("/seguimentos", { sessao: token }).catch(() => null);
      return r?.ok ? new Set(r.dados.itens.map((i) => `${i.tipo}:${i.alvo}`)) : null;
    })();
    follows.set(request, current);
  }
  const keys = await current;
  return keys ? keys.has(`${kind}:${target}`) : null;
}

/** Usuário logado e o token, ou redireciona para /entrar voltando à página pedida. */
export async function requireUser(request: Request): Promise<{ usuario: AccountUser; token: string }> {
  requireAccounts();
  const user = await requestUser(request);
  const token = sessionToken(request);
  if (!user || !token) {
    const { caminho: path, busca: search } = pageAddress(request);
    throw redirect(`/entrar?volta=${encodeURIComponent(path + search)}`);
  }
  return { usuario: user, token };
}

/** 404 nas páginas de conta com NEXO_CONTAS desligado. */
export function requireAccounts() {
  if (!config.contas) throw data({ title: "Página não encontrada" }, { status: 404 });
}

/** Recusa (403) um POST cuja origem não é o próprio site. */
export function requireSameOrigin(request: Request) {
  const expected = new URL(config.siteUrl ?? request.url).origin;
  const origin = request.headers.get("Origin") ?? refererOrigin(request.headers.get("Referer"));
  if (origin !== expected) throw data({ title: "Origem não permitida", status: 403 } satisfies Problem, { status: 403 });
}

function refererOrigin(referer: string | null): string | null {
  try {
    return referer ? new URL(referer).origin : null;
  } catch {
    return null;
  }
}

/** Endereço de volta depois de entrar: só caminhos do próprio site (nada de //outro-site). */
export function safeReturnTo(value: string | null | undefined): string {
  return value && /^\/(?!\/)[^\s\\]*$/.test(value) ? value : "/conta";
}

export type AccountReply<T> = { ok: true; status: number; dados: T } | { ok: false; status: number; problema: Problem };

/** POST numa rota /interno/conta; 4xx viram { ok: false, problema } para a página mostrar. */
export async function callAccount<T>(path: string, body: Record<string, unknown>): Promise<AccountReply<T>> {
  const reply = await postInternalJson(`/interno/conta${path}`, body);
  if (reply.ok) {
    const text = await reply.text();
    return { ok: true, status: reply.status, dados: (text ? JSON.parse(text) : null) as T };
  }
  let problem: Problem;
  try {
    problem = (await reply.json()) as Problem;
  } catch {
    problem = { title: reply.statusText };
  }
  if (reply.status >= 500 && reply.status !== 503) console.error(`[conta] ${reply.status} em ${path}`, problem);
  return { ok: false, status: reply.status, problema: { ...problem, status: reply.status } };
}

/** IP do visitante (limites do backend) e o User-Agent (descrição da sessão, "Firefox em Linux"). */
export function requestOrigin(request: Request): { ip?: string; userAgent?: string } {
  return { ip: visitorIp(request) || undefined, userAgent: request.headers.get("User-Agent")?.slice(0, 512) };
}

/** Corpo do formulário; vazio quando o POST não traz um (Content-Type ausente ou de outro tipo). */
export async function readForm(request: Request): Promise<FormData> {
  return request.formData().catch(() => new FormData());
}

/** Campo de texto de um formulário ("" quando ausente). */
export function field(formData: FormData, name: string): string {
  const value = formData.get(name);
  return typeof value === "string" ? value : "";
}

/** Campos do perfil no formulário, como a API os recebe. */
export function formProfile(f: FormData) {
  return { nome: field(f, "nome"), nascimento: field(f, "nascimento") || null, uf: field(f, "uf"), perfil: field(f, "perfil") };
}

/** Erro de formulário: a mensagem e, quando a API apontou um, o campo (para mostrar a mensagem junto dele). */
export type FormError = { erro: string; campo?: string };

export function problemError(p: Problem): FormError {
  const errors = p.erros ?? [];
  return errors.length === 1 && p.status === 400 ? { erro: errors[0].mensagem, campo: errors[0].campo } : { erro: problemMessage(p) };
}

/** Mensagem de um problema para o formulário: o detalhe da API ou um texto padrão por status. */
export function problemMessage(p: Problem): string {
  if (p.status === 429) return p.detail ?? "Muitas tentativas. Tente de novo mais tarde.";
  if (p.status === 503) return p.detail ?? "Serviço temporariamente indisponível. Tente de novo em alguns minutos.";
  if (p.erros?.length) return p.erros.map((e) => e.mensagem).join(" ");
  return p.detail ?? p.title ?? "Não foi possível concluir. Tente de novo.";
}
