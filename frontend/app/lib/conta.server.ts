import { data, redirect } from "react-router";
import { ipDoVisitante, postarInternoJson } from "./api.server";
import { config } from "./config.server";
import type { Problema } from "./problema";
import { enderecoDaPagina } from "./url";
import type { Seguindo, TipoSeguimento, UsuarioConta } from "~/types/conta";

/*
 * Sessão de conta no servidor do site (docs/spec-contas-ia-infra.md, 2.3). O navegador só tem o cookie
 * __Host-nexo_sessao (HttpOnly, Secure, SameSite=Lax); o token vai para o backend em cada chamada e nunca aparece
 * na página. Quem não tem conta não recebe cookie nenhum.
 *
 * POST: toda action de conta confere a origem (Origin, ou Referer na falta dele) contra NEXO_SITE_URL, além do
 * SameSite=Lax do cookie (proteção contra CSRF).
 */

export const COOKIE_SESSAO = "__Host-nexo_sessao";

/** Token da sessão no cookie, ou null. */
export function tokenDaSessao(request: Request): string | null {
  const cookies = request.headers.get("Cookie") ?? "";
  for (const parte of cookies.split(";")) {
    const [nome, ...valor] = parte.trim().split("=");
    if (nome === COOKIE_SESSAO) {
      const token = valor.join("=");
      return /^[A-Za-z0-9_-]{20,100}$/.test(token) ? token : null;
    }
  }
  return null;
}

/** Validade da sessão no backend (SessoesConta.VALIDADE), renovada a cada uso. */
const VALIDADE_SEGUNDOS = 30 * 24 * 3600;

export function cookieSessao(token: string): string {
  return `${COOKIE_SESSAO}=${token}; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=${VALIDADE_SEGUNDOS}`;
}

export function cookieSessaoApagado(): string {
  return `${COOKIE_SESSAO}=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0`;
}

/** invalida: o backend recusou o token (401). Com o backend fora, usuario é null e invalida é false. */
type Consulta = { usuario: UsuarioConta | null; invalida: boolean };

const consultas = new WeakMap<Request, Promise<Consulta>>();

function consultarSessao(request: Request, token: string): Promise<Consulta> {
  let atual = consultas.get(request);
  if (!atual) {
    atual = chamarConta<UsuarioConta>("/sessao", { sessao: token })
      .then((r): Consulta => (r.ok ? { usuario: r.dados, invalida: false } : { usuario: null, invalida: r.status === 401 }))
      .catch((): Consulta => ({ usuario: null, invalida: false }));
    consultas.set(request, atual);
  }
  return atual;
}

/** Usuário da sessão do cookie (uma consulta ao backend por requisição), ou null. */
export async function usuarioDaRequisicao(request: Request): Promise<UsuarioConta | null> {
  if (!config.contas) return null;
  const token = tokenDaSessao(request);
  return token ? (await consultarSessao(request, token)).usuario : null;
}

/**
 * Middleware do root. Com cookie de sessão, a resposta é pessoal: Cache-Control private, no-store (nenhum proxy
 * guarda uma página com o e-mail de alguém). Se a requisição consultou a sessão, renova o cookie (a validade no
 * backend também é renovada) ou o apaga quando o backend recusou o token. Uma action que já escreveu Set-Cookie
 * (entrar, sair) prevalece.
 */
export async function manterSessao(request: Request, proxima: () => Promise<Response>): Promise<Response> {
  const resposta = await proxima();
  if (!(request.headers.get("Cookie") ?? "").includes(`${COOKIE_SESSAO}=`)) return resposta;
  resposta.headers.set("Cache-Control", "private, no-store");
  if (resposta.headers.has("Set-Cookie")) return resposta;
  const token = tokenDaSessao(request);
  const consulta = token ? consultas.get(request) : undefined;
  if (!token) resposta.headers.append("Set-Cookie", cookieSessaoApagado());
  else if (consulta) {
    const { usuario, invalida } = await consulta;
    if (usuario) resposta.headers.append("Set-Cookie", cookieSessao(token));
    else if (invalida) resposta.headers.append("Set-Cookie", cookieSessaoApagado());
  }
  return resposta;
}

const seguimentos = new WeakMap<Request, Promise<Set<string> | null>>();

/**
 * Se a pessoa logada segue o item: true ou false; null sem sessão (o botão "Seguir" leva a /entrar). Uma consulta
 * ao backend por requisição, compartilhada pelos loaders da página.
 */
export async function estaSeguindo(request: Request, tipo: TipoSeguimento, alvo: string | number = ""): Promise<boolean | null> {
  if (!config.contas) return null;
  let atual = seguimentos.get(request);
  if (!atual) {
    atual = (async () => {
      const token = tokenDaSessao(request);
      if (!token || !(await usuarioDaRequisicao(request))) return null;
      const r = await chamarConta<Seguindo>("/seguimentos", { sessao: token }).catch(() => null);
      return r?.ok ? new Set(r.dados.itens.map((i) => `${i.tipo}:${i.alvo}`)) : null;
    })();
    seguimentos.set(request, atual);
  }
  const chaves = await atual;
  return chaves ? chaves.has(`${tipo}:${alvo}`) : null;
}

/** Usuário logado e o token, ou redireciona para /entrar voltando à página pedida. */
export async function exigirUsuario(request: Request): Promise<{ usuario: UsuarioConta; token: string }> {
  exigirContas();
  const usuario = await usuarioDaRequisicao(request);
  const token = tokenDaSessao(request);
  if (!usuario || !token) {
    const { caminho, busca } = enderecoDaPagina(request);
    throw redirect(`/entrar?volta=${encodeURIComponent(caminho + busca)}`);
  }
  return { usuario, token };
}

/** 404 nas páginas de conta com NEXO_CONTAS desligado. */
export function exigirContas() {
  if (!config.contas) throw data({ title: "Página não encontrada" }, { status: 404 });
}

/** Recusa (403) um POST cuja origem não é o próprio site. */
export function exigirMesmaOrigem(request: Request) {
  const esperado = new URL(config.siteUrl ?? request.url).origin;
  const origem = request.headers.get("Origin") ?? origemDoReferer(request.headers.get("Referer"));
  if (origem !== esperado) throw data({ title: "Origem não permitida", status: 403 } satisfies Problema, { status: 403 });
}

function origemDoReferer(referer: string | null): string | null {
  try {
    return referer ? new URL(referer).origin : null;
  } catch {
    return null;
  }
}

/** Endereço de volta depois de entrar: só caminhos do próprio site (nada de //outro-site). */
export function voltaSegura(valor: string | null | undefined): string {
  return valor && /^\/(?!\/)[^\s\\]*$/.test(valor) ? valor : "/conta";
}

export type RespostaConta<T> = { ok: true; status: number; dados: T } | { ok: false; status: number; problema: Problema };

/** POST numa rota /interno/conta; 4xx viram { ok: false, problema } para a página mostrar. */
export async function chamarConta<T>(caminho: string, corpo: Record<string, unknown>): Promise<RespostaConta<T>> {
  const resposta = await postarInternoJson(`/interno/conta${caminho}`, corpo);
  if (resposta.ok) {
    const texto = await resposta.text();
    return { ok: true, status: resposta.status, dados: (texto ? JSON.parse(texto) : null) as T };
  }
  let problema: Problema;
  try {
    problema = (await resposta.json()) as Problema;
  } catch {
    problema = { title: resposta.statusText };
  }
  if (resposta.status >= 500 && resposta.status !== 503) console.error(`[conta] ${resposta.status} em ${caminho}`, problema);
  return { ok: false, status: resposta.status, problema: { ...problema, status: resposta.status } };
}

/** IP do visitante (limites do backend) e o User-Agent (descrição da sessão, "Firefox em Linux"). */
export function origemDoPedido(request: Request): { ip?: string; userAgent?: string } {
  return { ip: ipDoVisitante(request) || undefined, userAgent: request.headers.get("User-Agent")?.slice(0, 512) };
}

/** Corpo do formulário; vazio quando o POST não traz um (Content-Type ausente ou de outro tipo). */
export async function lerFormulario(request: Request): Promise<FormData> {
  return request.formData().catch(() => new FormData());
}

/** Campo de texto de um formulário ("" quando ausente). */
export function campo(formulario: FormData, nome: string): string {
  const valor = formulario.get(nome);
  return typeof valor === "string" ? valor : "";
}

/** Campos do perfil no formulário, como a API os recebe. */
export function perfilDoFormulario(f: FormData) {
  return { nome: campo(f, "nome"), nascimento: campo(f, "nascimento") || null, uf: campo(f, "uf"), perfil: campo(f, "perfil") };
}

/** Erro de formulário: a mensagem e, quando a API apontou um, o campo (para mostrar a mensagem junto dele). */
export type ErroFormulario = { erro: string; campo?: string };

export function erroDoProblema(p: Problema): ErroFormulario {
  const erros = p.erros ?? [];
  return erros.length === 1 && p.status === 400 ? { erro: erros[0].mensagem, campo: erros[0].campo } : { erro: mensagemDoProblema(p) };
}

/** Mensagem de um problema para o formulário: o detalhe da API ou um texto padrão por status. */
export function mensagemDoProblema(p: Problema): string {
  if (p.status === 429) return p.detail ?? "Muitas tentativas. Tente de novo mais tarde.";
  if (p.status === 503) return p.detail ?? "Serviço temporariamente indisponível. Tente de novo em alguns minutos.";
  if (p.erros?.length) return p.erros.map((e) => e.mensagem).join(" ");
  return p.detail ?? p.title ?? "Não foi possível concluir. Tente de novo.";
}
