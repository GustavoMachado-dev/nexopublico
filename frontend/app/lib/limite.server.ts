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
      title: "Muitas páginas em pouco tempo",
      status: 429,
      detail: `Este endereço abriu mais de ${POR_MINUTO} páginas por minuto. Tente de novo em ${segundos} s.`,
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
