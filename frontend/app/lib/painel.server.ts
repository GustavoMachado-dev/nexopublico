import { createHmac, timingSafeEqual } from "node:crypto";
import { data, redirect } from "react-router";
import { obterAdmin, enviarAdmin } from "./api.server";
import { config } from "./config.server";

/*
 * Painel de administração isolado (/painel). Totalmente separado das contas de usuário: rota, cookie e sessão
 * próprios. Só o servidor do site conhece a credencial de /admin do backend (config.painel.admin) — o navegador
 * nunca a vê, e o backend não expõe /admin pelo proxy público. As páginas saem com noindex e sem cache.
 *
 * A sessão do painel é um cookie assinado (HMAC-SHA256) com a própria senha do painel como chave: trocar a senha
 * invalida as sessões abertas. Sem estado no servidor, sobrevive a reinícios.
 */

const COOKIE_PAINEL = "__Host-nexo_painel";
const VALIDADE_MS = 8 * 3600 * 1000; // 8 horas

/** 404 quando o painel está desligado (sem NEXO_PAINEL_SENHA/NEXO_ADMIN_SENHA). */
export function exigirPainelHabilitado(): void {
  if (!config.painel) throw data({ title: "Página não encontrada" }, { status: 404 });
}

function assinar(expiraEm: number, segredo: string): string {
  return createHmac("sha256", segredo).update(String(expiraEm)).digest("base64url");
}

export function criarTokenPainel(): string {
  const painel = config.painel;
  if (!painel) throw data({ title: "Página não encontrada" }, { status: 404 });
  const expiraEm = Date.now() + VALIDADE_MS;
  return `${expiraEm}.${assinar(expiraEm, painel.senha)}`;
}

function tokenValido(token: string): boolean {
  if (!config.painel) return false;
  const ponto = token.indexOf(".");
  if (ponto < 0) return false;
  const expiraEm = Number(token.slice(0, ponto));
  const assinatura = token.slice(ponto + 1);
  if (!Number.isFinite(expiraEm) || expiraEm < Date.now()) return false;
  const esperada = Buffer.from(assinar(expiraEm, config.painel.senha));
  const recebida = Buffer.from(assinatura);
  return esperada.length === recebida.length && timingSafeEqual(esperada, recebida);
}

/** Sessão do painel válida no cookie? */
export function temSessaoPainel(request: Request): boolean {
  const cookies = request.headers.get("Cookie") ?? "";
  for (const parte of cookies.split(";")) {
    const [nome, ...valor] = parte.trim().split("=");
    if (nome === COOKIE_PAINEL) return tokenValido(valor.join("="));
  }
  return false;
}

// O prefixo __Host- exige Path=/ (e Secure, sem Domain): é o cookie mais restrito. O escopo ao painel é lógico
// (só painel.server lê e valida este cookie), não por Path.
export function cookiePainel(token: string): string {
  return `${COOKIE_PAINEL}=${token}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${VALIDADE_MS / 1000}`;
}

export function cookiePainelApagado(): string {
  return `${COOKIE_PAINEL}=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0`;
}

/** Exige sessão do painel; sem ela, manda para o login voltando à página pedida. */
export function exigirPainel(request: Request): void {
  exigirPainelHabilitado();
  if (!temSessaoPainel(request)) {
    const { pathname, search } = new URL(request.url);
    throw redirect(`/painel/entrar?volta=${encodeURIComponent(pathname + search)}`);
  }
}

/** Compara a senha digitada com a do painel, em tempo constante. */
export function senhaDoPainelCorreta(senha: string): boolean {
  if (!config.painel) return false;
  const a = Buffer.from(senha);
  const b = Buffer.from(config.painel.senha);
  return a.length === b.length && timingSafeEqual(a, b);
}

/** Recusa (403) um POST do painel cuja origem não é o próprio site. */
export function exigirMesmaOrigemPainel(request: Request): void {
  const esperado = new URL(config.siteUrl ?? request.url).origin;
  const referer = request.headers.get("Referer");
  let origem = request.headers.get("Origin");
  if (!origem && referer) {
    try {
      origem = new URL(referer).origin;
    } catch {
      origem = null;
    }
  }
  if (origem !== esperado) throw data({ title: "Origem não permitida", status: 403 }, { status: 403 });
}

/** Caminho de volta seguro depois do login (só caminhos de /painel). */
export function voltaPainel(valor: string | null | undefined): string {
  return valor && /^\/painel(?!\/entrar)(?:\/[^\s\\]*)?$/.test(valor) ? valor : "/painel";
}

// --- Fila de cargas do backend (via credencial de /admin) ---

export type SituacaoEtapa = "CONCLUIDA" | "SEM_MUDANCAS" | "INDISPONIVEL" | "FALHOU" | "RECUSADA";

/** Uma etapa de uma carga (um recurso da Câmara). */
export type Etapa = {
  cargaId: number | null;
  recurso: string;
  referencia: number | null;
  situacao: SituacaoEtapa;
  linhasLidas: number;
  linhasGravadas: number;
  linhasIgnoradas: number;
  duracaoMs: number;
  erro: string | null;
};

export type TipoCarga = "cadastros" | "ano" | "proposicoes" | "eventos" | "votacoes" | "despesas" | "resumos";
export type SituacaoTarefa = "PENDENTE" | "EXECUTANDO" | "CONCLUIDA" | "FALHOU" | "CANCELADA";

export type Tarefa = {
  id: number;
  tipo: TipoCarga;
  valor: number;
  forcar: boolean;
  descricao: string;
  situacao: SituacaoTarefa;
  enfileiradaEm: string | null;
  iniciadaEm: string | null;
  concluidaEm: string | null;
  erro: string | null;
  etapas: Etapa[];
};

export type EstadoFila = {
  executando: Tarefa | null;
  pendentes: Tarefa[];
  concluidas: Tarefa[];
};

export function filaEstado(): Promise<EstadoFila> {
  return obterAdmin<EstadoFila>("/admin/cargas/fila");
}

/** Enfileira uma carga. { aceito } no 202; { invalido } no 400 (tipo/valor); lança nos demais. */
export async function enfileirarCarga(
  tipo: TipoCarga,
  valor: number,
  forcar: boolean,
): Promise<{ aceito: boolean; invalido: boolean }> {
  const resposta = await enviarAdmin("POST", "/admin/cargas/fila", { tipo, valor, forcar });
  if (resposta.status === 400) return { aceito: false, invalido: true };
  if (resposta.status !== 202) throw new Error(`Backend respondeu ${resposta.status} ao enfileirar a carga`);
  return { aceito: true, invalido: false };
}

/** Cancela uma tarefa ainda pendente da fila. */
export async function cancelarTarefa(id: number): Promise<void> {
  const resposta = await enviarAdmin("DELETE", `/admin/cargas/fila/${id}`);
  if (!resposta.ok) throw new Error(`Backend respondeu ${resposta.status} ao cancelar a tarefa`);
}

/** Limpa o histórico de tarefas terminadas da fila. */
export async function limparHistorico(): Promise<void> {
  const resposta = await enviarAdmin("POST", "/admin/cargas/fila/limpar-historico");
  if (!resposta.ok) throw new Error(`Backend respondeu ${resposta.status} ao limpar o histórico`);
}
