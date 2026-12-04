/**
 * Isolated admin panel (/painel). Completely separate from user accounts: its own route, cookie and session.
 * Only the site's server knows the backend's /admin credential (config.panel.admin) — the browser never sees it,
 * and the backend does not expose /admin through the public proxy. Pages are served with noindex and no cache.
 *
 * The panel session is a signed cookie (HMAC-SHA256) keyed with the panel password and a random secret of this process:
 * changing the password or restarting the server ends every open session. Signing out also revokes the token on the
 * server until it expires, so a copied cookie stops working at once.
 *
 * Sign-in: at most 5 wrong passwords per client (IP, or IPv6 /64) in 15 minutes; then the client waits out the window
 * without the password being checked. Every sign-in, failure and block goes to the log, without the IP. The proxy can
 * also restrict /painel to a list of IPs (NEXO_PAINEL_IPS in implantacao/Caddyfile). Security report 20, M3.
 *
 * @module ~/lib/panel.server
 * @layer application
 */
import { createHmac, randomBytes, timingSafeEqual } from "node:crypto";
import { data, redirect } from "react-router";
import { singleton } from "~/core/singleton";
import { backend, logger } from "~/infra/container.server";
import { ipKey, visitorIp } from "~/infra/http/visitor.server";
import { config } from "./config.server";

const PANEL_COOKIE = "__Host-nexo_painel";
/** 8 hours */
const VALIDITY_MS = 8 * 3600 * 1000;
/** Wrong passwords a client may type within FAILURE_WINDOW_MS before it is blocked. */
const MAX_FAILURES = 5;
/** 15 minutes */
const FAILURE_WINDOW_MS = 15 * 60 * 1000;
/** Bound of the per-client failure list; above it, the oldest client goes. */
const MAX_CLIENTS = 10_000;

const log = logger.child("painel");

/** Random secret of this process, part of the session key: a restart ends every panel session. */
const processSecret = singleton("panel-process-secret", () => randomBytes(32).toString("base64url"));

/** Tokens revoked by "Sair", with their expiry; an expired token is rejected anyway and leaves the list. */
const revokedTokens = singleton("panel-revoked-tokens", () => new Map<string, number>());

/** Times of the recent wrong passwords of each client (IP, or IPv6 /64). */
const failures = singleton("panel-sign-in-failures", () => new Map<string, number[]>());

/** 404 when the panel is disabled (no NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA). */
export function requirePanelEnabled(): void {
  if (!config.panel) throw data({ title: "Página não encontrada" }, { status: 404 });
}

function sign(expiresAt: number, password: string): string {
  return createHmac("sha256", `${processSecret}:${password}`).update(String(expiresAt)).digest("base64url");
}

/**
 * Signed panel session token (expiry + HMAC with the panel password).
 *
 * @throws A 404 route error when the panel is disabled.
 */
export function createPanelToken(): string {
  const panel = config.panel;
  if (!panel) throw data({ title: "Página não encontrada" }, { status: 404 });
  const expiresAt = Date.now() + VALIDITY_MS;
  return `${expiresAt}.${sign(expiresAt, panel.password)}`;
}

function validToken(token: string): boolean {
  if (!config.panel) return false;
  const point = token.indexOf(".");
  if (point < 0) return false;
  const expiresAt = Number(token.slice(0, point));
  const signature = token.slice(point + 1);
  if (!Number.isFinite(expiresAt) || expiresAt < Date.now() || revokedTokens.has(token)) return false;
  const expected = Buffer.from(sign(expiresAt, config.panel.password));
  const received = Buffer.from(signature);
  return expected.length === received.length && timingSafeEqual(expected, received);
}

function cookieToken(request: Request): string | null {
  const cookies = request.headers.get("Cookie") ?? "";
  for (const part of cookies.split(";")) {
    const [name, ...value] = part.trim().split("=");
    if (name === PANEL_COOKIE) return value.join("=");
  }
  return null;
}

/** Is there a valid panel session in the cookie? */
export function hasPanelSession(request: Request): boolean {
  const token = cookieToken(request);
  return token !== null && validToken(token);
}

/** Ends the cookie's panel session on the server ("Sair"): the token stays rejected until it would expire. */
export function revokePanelSession(request: Request): void {
  const token = cookieToken(request);
  if (token === null || !validToken(token)) return;
  const now = Date.now();
  for (const [revoked, expiresAt] of revokedTokens) if (expiresAt < now) revokedTokens.delete(revoked);
  revokedTokens.set(token, Number(token.slice(0, token.indexOf("."))));
  log.info("panel.sign_out");
}

// The __Host- prefix requires Path=/ (and Secure, without Domain): it is the most restricted cookie. Scoping to the
// panel is logical (only painel.server reads and validates this cookie), not by Path.
/**
 * Set-Cookie value of the panel session.
 *
 * @param token - Token from {@link createPanelToken}.
 */
export function panelCookie(token: string): string {
  return `${PANEL_COOKIE}=${token}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${VALIDITY_MS / 1000}`;
}

/** Set-Cookie value that deletes the panel session. */
export function clearedPanelCookie(): string {
  return `${PANEL_COOKIE}=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0`;
}

/** Requires a panel session; without one, redirects to the login, returning to the requested page afterwards. */
export function requirePanel(request: Request): void {
  requirePanelEnabled();
  if (!hasPanelSession(request)) {
    const { pathname, search } = new URL(request.url);
    throw redirect(`/painel/entrar?volta=${encodeURIComponent(pathname + search)}`);
  }
}

/** Result of a panel sign-in: the session token, or the message for the form. */
export type PanelSignIn = { ok: true; token: string } | { ok: false; error: string };

/**
 * Checks the typed password for the client of the request, at most MAX_FAILURES wrong ones in FAILURE_WINDOW_MS.
 * A blocked client gets the waiting time without the password being checked, so guessing gains nothing.
 *
 * @throws A 404 route error when the panel is disabled.
 */
export function panelSignIn(request: Request, password: string): PanelSignIn {
  requirePanelEnabled();
  const client = ipKey(visitorIp(request));
  const now = Date.now();
  const recent = (failures.get(client) ?? []).filter((t) => t > now - FAILURE_WINDOW_MS);
  if (recent.length >= MAX_FAILURES) {
    const minutes = Math.ceil((recent[0] + FAILURE_WINDOW_MS - now) / 60_000);
    log.warn("panel.sign_in_blocked", { failures: recent.length, minutes });
    return { ok: false, error: `Muitas tentativas erradas. Tente de novo em ${minutes} min.` };
  }
  if (panelPasswordCorrect(password)) {
    failures.delete(client);
    log.info("panel.sign_in");
    return { ok: true, token: createPanelToken() };
  }
  recent.push(now);
  if (!failures.has(client) && failures.size >= MAX_CLIENTS) failures.delete(failures.keys().next().value as string);
  failures.set(client, recent);
  log.warn("panel.sign_in_failed", { failures: recent.length });
  return { ok: false, error: "Senha incorreta." };
}

/** Compares the typed password with the panel's, in constant time. */
export function panelPasswordCorrect(password: string): boolean {
  if (!config.panel) return false;
  const a = Buffer.from(password);
  const b = Buffer.from(config.panel.password);
  return a.length === b.length && timingSafeEqual(a, b);
}

/** Rejects (403) a panel POST whose origin is not the site itself. */
export function requirePanelSameOrigin(request: Request): void {
  const expected = new URL(config.siteUrl ?? request.url).origin;
  const referer = request.headers.get("Referer");
  let origin = request.headers.get("Origin");
  if (!origin && referer) {
    try {
      origin = new URL(referer).origin;
    } catch {
      origin = null;
    }
  }
  if (origin !== expected) throw data({ title: "Origem não permitida", status: 403 }, { status: 403 });
}

/** Safe return path after login (only /painel paths). */
export function panelReturnTo(value: string | null | undefined): string {
  return value && /^\/painel(?!\/entrar)(?:\/[^\s\\]*)?$/.test(value) ? value : "/painel";
}

// --- Backend data load queue (via the /admin credential) ---

/** Outcome of one step (one Chamber resource) of a data load. */
export type StepStatus = "CONCLUIDA" | "SEM_MUDANCAS" | "INDISPONIVEL" | "FALHOU" | "RECUSADA";

/** One step of a data load (one Chamber resource). */
export type Step = {
  cargaId: number | null;
  recurso: string;
  referencia: number | null;
  situacao: StepStatus;
  linhasLidas: number;
  linhasGravadas: number;
  linhasIgnoradas: number;
  duracaoMs: number;
  erro: string | null;
};

/** Kinds of data load the panel can enqueue. */
export type LoadKind = "cadastros" | "ano" | "proposicoes" | "eventos" | "votacoes" | "despesas" | "resumos";
/** Status of a queued data load task. */
export type TaskStatus = "PENDENTE" | "EXECUTANDO" | "CONCLUIDA" | "FALHOU" | "CANCELADA";

/** A data load task: what it loads, its status, timestamps and live steps. */
export type Task = {
  id: number;
  tipo: LoadKind;
  valor: number;
  forcar: boolean;
  descricao: string;
  situacao: TaskStatus;
  enfileiradaEm: string | null;
  iniciadaEm: string | null;
  concluidaEm: string | null;
  erro: string | null;
  etapas: Step[];
};

/** The data load queue: the running task, the pending ones and the recent history. */
export type QueueState = {
  executando: Task | null;
  pendentes: Task[];
  concluidas: Task[];
};

/**
 * Current state of the data load queue.
 *
 * @endpoint GET /admin/cargas/fila
 */
export function queueState(): Promise<QueueState> {
  return backend.admin.get<QueueState>("/admin/cargas/fila");
}

/**
 * Enqueues a data load. { aceito } on 202; { invalido } on 400 (kind/value); throws on anything else.
 *
 * @endpoint POST /admin/cargas/fila
 */
export async function enqueueLoad(kind: LoadKind, value: number, force: boolean): Promise<{ accepted: boolean; invalid: boolean }> {
  const reply = await backend.admin.send("POST", "/admin/cargas/fila", { tipo: kind, valor: value, forcar: force });
  if (reply.status === 400) return { accepted: false, invalid: true };
  if (reply.status !== 202) throw new Error(`Backend respondeu ${reply.status} ao enfileirar a carga`);
  return { accepted: true, invalid: false };
}

/**
 * Cancels a still-pending task in the queue.
 *
 * @endpoint DELETE /admin/cargas/fila/{id}
 */
export async function cancelTask(id: number): Promise<void> {
  const reply = await backend.admin.send("DELETE", `/admin/cargas/fila/${id}`);
  if (!reply.ok) throw new Error(`Backend respondeu ${reply.status} ao cancelar a tarefa`);
}

/**
 * Clears the queue's history of finished tasks.
 *
 * @endpoint POST /admin/cargas/fila/limpar-historico
 */
export async function clearHistory(): Promise<void> {
  const reply = await backend.admin.send("POST", "/admin/cargas/fila/limpar-historico");
  if (!reply.ok) throw new Error(`Backend respondeu ${reply.status} ao limpar o histórico`);
}
