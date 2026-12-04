/**
 * Account session on the site's server (docs/spec-contas-ia-infra.md, 2.3). The browser only has the
 * __Host-nexo_sessao cookie (HttpOnly, Secure, SameSite=Lax); the token goes to the backend on each call and never
 * appears in the page. People without an account get no cookie at all.
 *
 * POST: every account action checks the origin (Origin, or Referer when it is missing) against NEXO_SITE_URL, in
 * addition to the cookie's SameSite=Lax (CSRF protection). Form bodies above 64 KB are refused before being read whole.
 *
 * Cost of a forged cookie: only a token in the exact format the backend issues reaches it, and a token it rejected is
 * not sent again for a minute (security report 20, M1).
 *
 * @module ~/lib/account.server
 * @layer application
 */
import { data, redirect } from "react-router";
import { singleton } from "~/core/singleton";
import { backend, logger } from "~/infra/container.server";
import { userAgent, visitorIp } from "~/infra/http/visitor.server";
import { config } from "./config.server";
import type { Problem } from "./problem";
import { pageAddress } from "./url";
import type { Following, FollowTargetType, AccountUser } from "~/types/account";

/** Name of the session cookie; the __Host- prefix binds it to this host, over HTTPS, with Path=/. */
export const SESSION_COOKIE = "__Host-nexo_sessao";

/** Format of the tokens the backend issues: 32 random bytes in base64url, without padding (43 characters). */
const TOKEN_FORMAT = /^[A-Za-z0-9_-]{43}$/;

/** Session token from the cookie, or null (also for a value in any format the backend never issues). */
export function sessionToken(request: Request): string | null {
  const cookies = request.headers.get("Cookie") ?? "";
  for (const part of cookies.split(";")) {
    const [name, ...value] = part.trim().split("=");
    if (name === SESSION_COOKIE) {
      const token = value.join("=");
      return TOKEN_FORMAT.test(token) ? token : null;
    }
  }
  return null;
}

/** Session validity in the backend (AccountSessions.VALIDITY), renewed on each use. */
const VALIDITY_SECONDS = 30 * 24 * 3600;

/**
 * Set-Cookie value that stores (or renews) the session token for 30 days.
 *
 * @param token - Session token issued by the backend.
 */
export function sessionCookie(token: string): string {
  return `${SESSION_COOKIE}=${token}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${VALIDITY_SECONDS}`;
}

/** Set-Cookie value that deletes the session cookie. */
export function clearedSessionCookie(): string {
  return `${SESSION_COOKIE}=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0`;
}

/** `invalid`: the backend rejected the token (401). With the backend down, `user` is null and `invalid` false. */
type Query = { user: AccountUser | null; invalid: boolean };

const queries = new WeakMap<Request, Promise<Query>>();

/** How long a token the backend rejected is answered here without asking it again. */
const REJECTED_TTL_MS = 60_000;
/** Bound of the rejected-token list; above it, the oldest entry goes. */
const REJECTED_MAX = 10_000;

/**
 * Tokens the backend rejected (401), with the time until which they are rejected here. A rejected token never
 * becomes valid again, so the list only saves the backend from a page that keeps sending the same forged cookie.
 */
const rejectedTokens = singleton("rejected-session-tokens", () => new Map<string, number>());

function recentlyRejected(token: string): boolean {
  const until = rejectedTokens.get(token);
  if (until === undefined) return false;
  if (until > Date.now()) return true;
  rejectedTokens.delete(token);
  return false;
}

function rememberRejected(token: string) {
  if (rejectedTokens.size >= REJECTED_MAX) rejectedTokens.delete(rejectedTokens.keys().next().value as string);
  rejectedTokens.set(token, Date.now() + REJECTED_TTL_MS);
}

function querySession(request: Request, token: string): Promise<Query> {
  let current = queries.get(request);
  if (!current) {
    current = recentlyRejected(token)
      ? Promise.resolve<Query>({ user: null, invalid: true })
      : callAccount<AccountUser>("/sessao", { sessao: token })
          .then((r): Query => {
            if (r.ok) return { user: r.data, invalid: false };
            if (r.status === 401) rememberRejected(token);
            return { user: null, invalid: r.status === 401 };
          })
          .catch((): Query => ({ user: null, invalid: false }));
    queries.set(request, current);
  }
  return current;
}

/** User of the cookie's session (one backend query per request), or null. */
export async function requestUser(request: Request): Promise<AccountUser | null> {
  if (!config.accounts) return null;
  const token = sessionToken(request);
  return token ? (await querySession(request, token)).user : null;
}

/**
 * Root middleware. With a session cookie, the response is personal: Cache-Control private, no-store (no proxy
 * stores a page with someone's e-mail). If the request queried the session, it renews the cookie (the validity in
 * the backend is renewed too) or deletes it when the backend rejected the token. An action that already wrote
 * Set-Cookie (sign in, sign out) takes precedence.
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
    const { user, invalid } = await query;
    if (user) reply.headers.append("Set-Cookie", sessionCookie(token));
    else if (invalid) reply.headers.append("Set-Cookie", clearedSessionCookie());
  }
  return reply;
}

const follows = new WeakMap<Request, Promise<Set<string> | null>>();

/**
 * Whether the signed-in person follows the item: true or false; null without a session (the "Seguir" button leads
 * to /entrar). One backend query per request, shared by the page's loaders.
 */
export async function isFollowing(request: Request, kind: FollowTargetType, target: string | number = ""): Promise<boolean | null> {
  if (!config.accounts) return null;
  let current = follows.get(request);
  if (!current) {
    current = (async () => {
      const token = sessionToken(request);
      if (!token || !(await requestUser(request))) return null;
      const r = await callAccount<Following>("/seguimentos", { sessao: token }).catch(() => null);
      return r?.ok ? new Set(r.data.itens.map((i) => `${i.tipo}:${i.alvo}`)) : null;
    })();
    follows.set(request, current);
  }
  const keys = await current;
  return keys ? keys.has(`${kind}:${target}`) : null;
}

/** Signed-in user and the token, or redirects to /entrar, returning to the requested page afterwards. */
export async function requireUser(request: Request): Promise<{ user: AccountUser; token: string }> {
  requireAccounts();
  const user = await requestUser(request);
  const token = sessionToken(request);
  if (!user || !token) {
    const { path, search } = pageAddress(request);
    throw redirect(`/entrar?volta=${encodeURIComponent(path + search)}`);
  }
  return { user, token };
}

/** 404 on account pages when NEXO_CONTAS is disabled. */
export function requireAccounts() {
  if (!config.accounts) throw data({ title: "Página não encontrada" }, { status: 404 });
}

/** Rejects (403) a POST whose origin is not the site itself. */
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

/** Return address after signing in: only paths on the site itself (no //other-site). */
export function safeReturnTo(value: string | null | undefined): string {
  return value && /^\/(?!\/)[^\s\\]*$/.test(value) ? value : "/conta";
}

/**
 * Result of an /interno/conta call: the data, or the problem to show on the form.
 *
 * @typeParam T - Data of a successful reply.
 */
export type AccountReply<T> = { ok: true; status: number; data: T } | { ok: false; status: number; problem: Problem };

const log = logger.child("conta");

/**
 * POST to an /interno/conta route; 4xx become { ok: false, problem } for the page to show.
 *
 * @endpoint POST /interno/conta{path}
 */
export async function callAccount<T>(path: string, body: Record<string, unknown>): Promise<AccountReply<T>> {
  const reply = await backend.internal.post(`/interno/conta${path}`, body);
  if (reply.ok) {
    const text = await reply.text();
    return { ok: true, status: reply.status, data: (text ? JSON.parse(text) : null) as T };
  }
  let problem: Problem;
  try {
    problem = (await reply.json()) as Problem;
  } catch {
    problem = { title: reply.statusText };
  }
  if (reply.status >= 500 && reply.status !== 503) log.error("account.call_failed", { path, status: reply.status, title: problem.title });
  return { ok: false, status: reply.status, problem: { ...problem, status: reply.status } };
}

/** Visitor's IP (backend limits) and User-Agent (session description, "Firefox em Linux"). */
export function requestOrigin(request: Request): { ip?: string; userAgent?: string } {
  return { ip: visitorIp(request) || undefined, userAgent: userAgent(request) || undefined };
}

/** Largest form body accepted, as in the proxy (implantacao/Caddyfile): the site's forms send a few hundred bytes. */
export const MAX_FORM_BYTES = 64 * 1024;

/**
 * Form body; empty when the POST has none (missing or different Content-Type).
 *
 * @throws A 413 route error when the body passes 64 KB. The body is read in chunks and dropped at the limit, so an
 * oversized POST never sits whole in memory, even without Content-Length.
 */
export async function readForm(request: Request): Promise<FormData> {
  if (Number(request.headers.get("Content-Length") ?? 0) > MAX_FORM_BYTES) throw formTooLarge();
  const body = await readLimited(request, MAX_FORM_BYTES);
  return new Response(body, { headers: { "Content-Type": request.headers.get("Content-Type") ?? "" } }).formData().catch(() => new FormData());
}

async function readLimited(request: Request, limit: number): Promise<Uint8Array<ArrayBuffer>> {
  const chunks: Uint8Array[] = [];
  let size = 0;
  const reader = request.body?.getReader();
  while (reader) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.byteLength;
    if (size > limit) {
      await reader.cancel();
      throw formTooLarge();
    }
    chunks.push(value);
  }
  const body = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) {
    body.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return body;
}

function formTooLarge() {
  return data({ title: "Formulário grande demais", status: 413 } satisfies Problem, { status: 413 });
}

/** Text field of a form ("" when missing). */
export function field(formData: FormData, name: string): string {
  const value = formData.get(name);
  return typeof value === "string" ? value : "";
}

/** Profile fields from the form, as the API receives them. */
export function formProfile(f: FormData) {
  return { nome: field(f, "nome"), nascimento: field(f, "nascimento") || null, uf: field(f, "uf"), perfil: field(f, "perfil") };
}

/** Form error: the message and, when the API pointed one out, the field (to show the message next to it). */
export type FormError = { error: string; field?: string };

/**
 * Form error of a backend problem: the field's message when the backend flagged exactly one field, else a general
 * message.
 *
 * @param p - Problem returned by the backend.
 */
export function problemError(p: Problem): FormError {
  const errors = p.erros ?? [];
  return errors.length === 1 && p.status === 400 ? { error: errors[0].mensagem, field: errors[0].campo } : { error: problemMessage(p) };
}

/** A problem's message for the form: the API's detail or a default text per status. */
export function problemMessage(p: Problem): string {
  if (p.status === 429) return p.detail ?? "Muitas tentativas. Tente de novo mais tarde.";
  if (p.status === 503) return p.detail ?? "Serviço temporariamente indisponível. Tente de novo em alguns minutos.";
  if (p.erros?.length) return p.erros.map((e) => e.mensagem).join(" ");
  return p.detail ?? p.title ?? "Não foi possível concluir. Tente de novo.";
}
