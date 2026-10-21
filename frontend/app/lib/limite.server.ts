import { isIPv6 } from "node:net";
import { data } from "react-router";
import { ipDoVisitante } from "./api.server";
import type { Problema } from "./problema";

/**
 * Limite de páginas por visitante no servidor do site (balde de fichas, como o da API): cada visitante tem até
 * RAJADA páginas seguidas, que se recompõem a POR_MINUTO por minuto. Conta o documento e a navegação entre
 * páginas (.data); arquivos estáticos não passam por aqui.
 *
 * Sem ele, um laço de páginas consumiria renderizações no servidor sem limite: as chamadas que o site faz à API
 * em nome do visitante têm limite lá, mas as consultas compartilhadas (cache do site) não.
 *
 * O visitante é o IP do cabeçalho do proxy (NEXO_CABECALHO_IP), com IPv6 por /64. Sem esse cabeçalho (ambiente
 * de desenvolvimento), não há limite. Em memória, por instância.
 *
 * A cada hora, o log recebe os totais de páginas e de recusas, sem nenhum IP (ver registrarNaHora).
 */

const POR_MINUTO = Number(process.env.NEXO_LIMITE_PAGINAS_POR_MINUTO ?? 60);
const RAJADA = Number(process.env.NEXO_LIMITE_PAGINAS_RAJADA ?? 30);
const LIMPAR_ACIMA_DE = 10_000;

type Balde = { fichas: number; atualizadoEm: number };
const baldes = new Map<string, Balde>();
let ultimaLimpeza = 0;

/** Segundos de espera das requisições recusadas, entre limitarPaginas e recusarSeLimitado. */
const recusadas = new WeakMap<Request, number>();

/**
 * Middleware externo: gasta uma ficha do visitante. Sem ficha, marca a requisição; recusarSeLimitado (mais
 * interno) lança o 429, e na volta este grava Retry-After e no-store na resposta. O cabeçalho é posto aqui
 * porque os headers de um erro lançado em middleware não chegam à resposta da página.
 */
export async function limitarPaginas(request: Request, proxima: () => Promise<Response>): Promise<Response> {
  const segundos = consumir(request);
  registrarNaHora(request, segundos > 0);
  if (segundos > 0) recusadas.set(request, segundos);
  const resposta = await proxima();
  if (segundos > 0) {
    resposta.headers.set("Retry-After", String(segundos));
    resposta.headers.set("Cache-Control", "no-store");
  }
  return resposta;
}

/** Middleware interno: lança o 429 da requisição marcada por limitarPaginas, que o ErrorBoundary mostra. */
export function recusarSeLimitado(request: Request) {
  const segundos = recusadas.get(request);
  if (segundos === undefined) return;
  throw data<Problema>(
    {
      title: "Limite de páginas atingido",
      status: 429,
      limite: "paginas",
      detail: `Este endereço IP passou de ${POR_MINUTO} páginas por minuto (até ${RAJADA} seguidas).`,
      retryAfter: segundos,
    },
    { status: 429 },
  );
}

/** Gasta uma ficha do visitante: 0 se havia ficha (ou o visitante é desconhecido); senão, segundos de espera. */
function consumir(request: Request): number {
  const ip = ipDoVisitante(request);
  if (!ip) return 0;
  const agora = Date.now();
  limparSeNecessario(agora);
  const chave = chaveDoIp(ip);
  const balde = baldes.get(chave) ?? { fichas: RAJADA, atualizadoEm: agora };
  recompor(balde, agora);
  baldes.set(chave, balde);
  if (balde.fichas >= 1) {
    balde.fichas -= 1;
    return 0;
  }
  return Math.max(1, Math.ceil((1 - balde.fichas) / (POR_MINUTO / 60)));
}

function recompor(balde: Balde, agora: number) {
  const segundos = (agora - balde.atualizadoEm) / 1000;
  balde.fichas = Math.min(RAJADA, balde.fichas + (segundos * POR_MINUTO) / 60);
  balde.atualizadoEm = agora;
}

/** Acima de LIMPAR_ACIMA_DE visitantes, remove os baldes cheios; no máximo uma vez por segundo. */
function limparSeNecessario(agora: number) {
  if (baldes.size <= LIMPAR_ACIMA_DE || agora - ultimaLimpeza < 1000) return;
  ultimaLimpeza = agora;
  for (const [chave, balde] of baldes) {
    recompor(balde, agora);
    if (balde.fichas >= RAJADA) baldes.delete(chave);
  }
}

/*
 * Totais por hora, para medir se o limite recusa pessoas que dividem um IP (CGNAT de operadoras, redes de
 * universidades e empresas). Dos endereços recusados, conta quantos navegadores distintos (User-Agent) cada um
 * usou na hora: vários indicam pessoas diferentes atrás do mesmo IP; um só, um único programa ou pessoa. O
 * User-Agent é só um indício: navegadores iguais na mesma versão têm o mesmo valor, e um programa pode variá-lo.
 *
 * Os IPs e User-Agents ficam em memória até o fim da hora e não são escritos. O resumo sai na primeira página
 * da hora seguinte; uma hora sem páginas não gera resumo.
 */
const MAXIMO_CHAVES_HORA = 100_000;
const MAXIMO_NAVEGADORES = 20;
const HORA_MS = 3_600_000;

type Hora = {
  inicio: number;
  paginas: number;
  recusadas: number;
  enderecos: Set<string>;
  /** Endereço recusado -> User-Agents usados por ele na hora (até MAXIMO_NAVEGADORES). */
  navegadores: Map<string, Set<string>>;
};
let hora: Hora | null = null;

function registrarNaHora(request: Request, recusada: boolean) {
  const ip = ipDoVisitante(request);
  if (!ip) return;
  const inicio = Math.floor(Date.now() / HORA_MS) * HORA_MS;
  if (hora?.inicio !== inicio) {
    if (hora) escreverResumo(hora);
    hora = { inicio, paginas: 0, recusadas: 0, enderecos: new Set(), navegadores: new Map() };
  }
  const chave = chaveDoIp(ip);
  hora.paginas += 1;
  if (hora.enderecos.size < MAXIMO_CHAVES_HORA) hora.enderecos.add(chave);
  if (recusada) hora.recusadas += 1;
  // Os navegadores de um endereço são contados em todas as páginas dele, a partir da primeira recusa.
  let navegadores = hora.navegadores.get(chave);
  if (!navegadores && recusada && hora.navegadores.size < MAXIMO_CHAVES_HORA) {
    navegadores = new Set();
    hora.navegadores.set(chave, navegadores);
  }
  if (navegadores && navegadores.size < MAXIMO_NAVEGADORES) {
    navegadores.add((request.headers.get("User-Agent") ?? "").slice(0, 512));
  }
}

function escreverResumo(h: Hora) {
  const porNavegadores = [...h.navegadores.values()].map((s) => s.size);
  const comVarios = porNavegadores.filter((n) => n >= 2).length;
  const enderecos = `${h.enderecos.size}${h.enderecos.size >= MAXIMO_CHAVES_HORA ? "+" : ""}`;
  console.info(
    `[limite] hora=${new Date(h.inicio).toISOString()} paginas=${h.paginas} enderecos=${enderecos} ` +
      `recusadas=${h.recusadas} enderecos_recusados=${h.navegadores.size} recusados_com_2_ou_mais_user_agents=${comVarios}`,
  );
}

/** IPv4: o endereço; IPv6: o prefixo /64 (os 4 primeiros grupos), como no backend (EnderecoIp). */
export function chaveDoIp(ip: string): string {
  if (!isIPv6(ip)) return ip;
  const mapeado = /^::ffff:(\d+\.\d+\.\d+\.\d+)$/i.exec(ip);
  if (mapeado) return mapeado[1];
  const [esquerda, direita = ""] = ip.split("::");
  const grupos = esquerda ? esquerda.split(":") : [];
  if (ip.includes("::")) {
    const depois = direita ? direita.split(":") : [];
    grupos.push(...Array(8 - grupos.length - depois.length).fill("0"), ...depois);
  }
  return grupos.slice(0, 4).map((g) => g.padStart(4, "0").toLowerCase()).join("") + "::/64";
}
