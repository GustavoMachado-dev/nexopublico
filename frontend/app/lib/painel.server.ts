import { createHmac, timingSafeEqual } from "node:crypto";
import { data, redirect } from "react-router";
import { getAdmin, sendAdmin } from "./api.server";
import { config } from "./config.server";

/*
 * Painel de administração isolado (/painel). Totalmente separado das contas de usuário: rota, cookie e sessão
 * próprios. Só o servidor do site conhece a credencial de /admin do backend (config.painel.admin) — o navegador
 * nunca a vê, e o backend não expõe /admin pelo proxy público. As páginas saem com noindex e sem cache.
 *
 * A sessão do painel é um cookie assinado (HMAC-SHA256) com a própria senha do painel como chave: trocar a senha
 * invalida as sessões abertas. Sem estado no servidor, sobrevive a reinícios.
 */

const PANEL_COOKIE = "__Host-nexo_painel";
const VALIDITY_MS = 8 * 3600 * 1000; // 8 horas

/** 404 quando o painel está desligado (sem NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA). */
export function requirePanelEnabled(): void {
  if (!config.painel) throw data({ title: "Página não encontrada" }, { status: 404 });
}

function sign(expiresAt: number, secret: string): string {
  return createHmac("sha256", secret).update(String(expiresAt)).digest("base64url");
}

export function createPanelToken(): string {
  const panel = config.painel;
  if (!panel) throw data({ title: "Página não encontrada" }, { status: 404 });
  const expiresAt = Date.now() + VALIDITY_MS;
  return `${expiresAt}.${sign(expiresAt, panel.senha)}`;
}

function validToken(token: string): boolean {
  if (!config.painel) return false;
  const point = token.indexOf(".");
  if (point < 0) return false;
  const expiresAt = Number(token.slice(0, point));
  const signature = token.slice(point + 1);
  if (!Number.isFinite(expiresAt) || expiresAt < Date.now()) return false;
  const expected = Buffer.from(sign(expiresAt, config.painel.senha));
  const received = Buffer.from(signature);
  return expected.length === received.length && timingSafeEqual(expected, received);
}

/** Sessão do painel válida no cookie? */
export function hasPanelSession(request: Request): boolean {
  const cookies = request.headers.get("Cookie") ?? "";
  for (const part of cookies.split(";")) {
    const [name, ...value] = part.trim().split("=");
    if (name === PANEL_COOKIE) return validToken(value.join("="));
  }
  return false;
}

// O prefixo __Host- exige Path=/ (e Secure, sem Domain): é o cookie mais restrito. O escopo ao painel é lógico
// (só painel.server lê e valida este cookie), não por Path.
export function panelCookie(token: string): string {
  return `${PANEL_COOKIE}=${token}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${VALIDITY_MS / 1000}`;
}

export function clearedPanelCookie(): string {
  return `${PANEL_COOKIE}=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0`;
}

/** Exige sessão do painel; sem ela, manda para o login voltando à página pedida. */
export function requirePanel(request: Request): void {
  requirePanelEnabled();
  if (!hasPanelSession(request)) {
    const { pathname, search } = new URL(request.url);
    throw redirect(`/painel/entrar?volta=${encodeURIComponent(pathname + search)}`);
  }
}

/** Compara a senha digitada com a do painel, em tempo constante. */
export function panelPasswordCorrect(password: string): boolean {
  if (!config.painel) return false;
  const a = Buffer.from(password);
  const b = Buffer.from(config.painel.senha);
  return a.length === b.length && timingSafeEqual(a, b);
}

/** Recusa (403) um POST do painel cuja origem não é o próprio site. */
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

/** Caminho de volta seguro depois do login (só caminhos de /painel). */
export function panelReturnTo(value: string | null | undefined): string {
  return value && /^\/painel(?!\/entrar)(?:\/[^\s\\]*)?$/.test(value) ? value : "/painel";
}

// --- Fila de cargas do backend (via credencial de /admin) ---

export type StepStatus = "CONCLUIDA" | "SEM_MUDANCAS" | "INDISPONIVEL" | "FALHOU" | "RECUSADA";

/** Uma etapa de uma carga (um recurso da Câmara). */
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

/** Enfileira uma carga. { aceito } no 202; { invalido } no 400 (tipo/valor); lança nos demais. */
export async function enqueueLoad(
  kind: LoadKind,
  value: number,
  force: boolean,
): Promise<{ aceito: boolean; invalido: boolean }> {
  const reply = await sendAdmin("POST", "/admin/cargas/fila", { tipo: kind, valor: value, forcar: force });
  if (reply.status === 400) return { aceito: false, invalido: true };
  if (reply.status !== 202) throw new Error(`Backend respondeu ${reply.status} ao enfileirar a carga`);
  return { aceito: true, invalido: false };
}

/** Cancela uma tarefa ainda pendente da fila. */
export async function cancelTask(id: number): Promise<void> {
  const reply = await sendAdmin("DELETE", `/admin/cargas/fila/${id}`);
  if (!reply.ok) throw new Error(`Backend respondeu ${reply.status} ao cancelar a tarefa`);
}

/** Limpa o histórico de tarefas terminadas da fila. */
export async function clearHistory(): Promise<void> {
  const reply = await sendAdmin("POST", "/admin/cargas/fila/limpar-historico");
  if (!reply.ok) throw new Error(`Backend respondeu ${reply.status} ao limpar o histórico`);
}
