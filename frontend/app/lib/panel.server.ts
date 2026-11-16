import { createHmac, timingSafeEqual } from "node:crypto";
import { data, redirect } from "react-router";
import { getAdmin, sendAdmin } from "./api.server";
import { config } from "./config.server";

/*
 * Isolated admin panel (/painel). Completely separate from user accounts: its own route, cookie and session.
 * Only the site's server knows the backend's /admin credential (config.panel.admin) — the browser never sees it,
 * and the backend does not expose /admin through the public proxy. Pages are served with noindex and no cache.
 *
 * The panel session is a signed cookie (HMAC-SHA256) keyed with the panel password itself: changing the password
 * invalidates open sessions. Stateless on the server, it survives restarts.
 */

const PANEL_COOKIE = "__Host-nexo_painel";
const VALIDITY_MS = 8 * 3600 * 1000; // 8 hours

/** 404 when the panel is disabled (no NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA). */
export function requirePanelEnabled(): void {
  if (!config.panel) throw data({ title: "Página não encontrada" }, { status: 404 });
}

function sign(expiresAt: number, secret: string): string {
  return createHmac("sha256", secret).update(String(expiresAt)).digest("base64url");
}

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
  if (!Number.isFinite(expiresAt) || expiresAt < Date.now()) return false;
  const expected = Buffer.from(sign(expiresAt, config.panel.password));
  const received = Buffer.from(signature);
  return expected.length === received.length && timingSafeEqual(expected, received);
}

/** Is there a valid panel session in the cookie? */
export function hasPanelSession(request: Request): boolean {
  const cookies = request.headers.get("Cookie") ?? "";
  for (const part of cookies.split(";")) {
    const [name, ...value] = part.trim().split("=");
    if (name === PANEL_COOKIE) return validToken(value.join("="));
  }
  return false;
}

// The __Host- prefix requires Path=/ (and Secure, without Domain): it is the most restricted cookie. Scoping to the
// panel is logical (only painel.server reads and validates this cookie), not by Path.
export function panelCookie(token: string): string {
  return `${PANEL_COOKIE}=${token}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${VALIDITY_MS / 1000}`;
}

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

export type LoadKind = "cadastros" | "ano" | "proposicoes" | "eventos" | "votacoes" | "despesas" | "resumos";
export type TaskStatus = "PENDENTE" | "EXECUTANDO" | "CONCLUIDA" | "FALHOU" | "CANCELADA";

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

export type QueueState = {
  executando: Task | null;
  pendentes: Task[];
  concluidas: Task[];
};

export function queueState(): Promise<QueueState> {
  return getAdmin<QueueState>("/admin/cargas/fila");
}

/** Enqueues a data load. { aceito } on 202; { invalido } on 400 (kind/value); throws on anything else. */
export async function enqueueLoad(
  kind: LoadKind,
  value: number,
  force: boolean,
): Promise<{ accepted: boolean; invalid: boolean }> {
  const reply = await sendAdmin("POST", "/admin/cargas/fila", { tipo: kind, valor: value, forcar: force });
  if (reply.status === 400) return { accepted: false, invalid: true };
  if (reply.status !== 202) throw new Error(`Backend respondeu ${reply.status} ao enfileirar a carga`);
  return { accepted: true, invalid: false };
}

/** Cancels a still-pending task in the queue. */
export async function cancelTask(id: number): Promise<void> {
  const reply = await sendAdmin("DELETE", `/admin/cargas/fila/${id}`);
  if (!reply.ok) throw new Error(`Backend respondeu ${reply.status} ao cancelar a tarefa`);
}

/** Clears the queue's history of finished tasks. */
export async function clearHistory(): Promise<void> {
  const reply = await sendAdmin("POST", "/admin/cargas/fila/limpar-historico");
  if (!reply.ok) throw new Error(`Backend respondeu ${reply.status} ao limpar o histórico`);
}
