import { obter, obterComCache } from "~/lib/api.server";
import type { Busca, Referencias, SituacaoDados, SituacaoFonte, Visitas, Publico } from "~/types/referencias";

/** Valores dos filtros (legislaturas, UFs, partidos, temas...). Mudam pouco: 10 minutos em memória. */
export function referencias(legislatura?: number) {
  return obterComCache<Referencias>("/api/referencias", 600, { legislatura });
}

export function situacaoDados() {
  return obterComCache<SituacaoDados>("/api/sobre/dados", 300);
}

/** Se a Câmara responde e se alguma carga foi recusada. O backend verifica a cada 5 minutos: 1 minuto em memória. */
export function situacaoFonte() {
  return obterComCache<SituacaoFonte>("/api/sobre/fonte", 60);
}

/** Visitas de hoje, da semana, do mês, do ano e total. 1 minuto em memória. */
export function visitas() {
  return obterComCache<Visitas>("/api/sobre/visitas", 60);
}

export function publico() {
  return obterComCache<Publico>("/api/sobre/publico", 300);
}

/** Busca global: deputados, proposições, partidos, órgãos, frentes e fornecedores num só resultado. */
export function buscarGlobal(request: Request, q: string, limite: number) {
  return obter<Busca>(request, "/api/busca", { q, limite });
}

/**
 * Ano mais recente já carregado de um recurso anual (ex.: despesas). Evita abrir uma página vazia em
 * janeiro, antes da primeira carga do ano.
 */
export async function anoMaisRecente(recurso: string): Promise<number> {
  const atual = new Date().getFullYear();
  try {
    const situacao = await situacaoDados();
    const anos = situacao.cargas.filter((c) => c.recurso === recurso && c.ano != null).map((c) => c.ano!);
    return anos.length ? Math.min(Math.max(...anos), atual) : atual;
  } catch {
    return atual;
  }
}

/** Anos com dados de um recurso, do mais recente para o mais antigo (para os seletores de ano). */
export async function anosDisponiveis(recurso: string): Promise<number[]> {
  try {
    const situacao = await situacaoDados();
    const anos = new Set(situacao.cargas.filter((c) => c.recurso === recurso && c.ano != null).map((c) => c.ano!));
    return [...anos].sort((a, b) => b - a);
  } catch {
    return [new Date().getFullYear()];
  }
}

/** Legislatura da URL, se existe na base; undefined sem parâmetro; false se inválida. */
export async function legislaturaValida(valor: string | null): Promise<number | undefined | false> {
  if (valor == null || valor === "") return undefined;
  const n = Number(valor);
  const { legislaturas } = await referencias();
  return legislaturas.some((l) => l.id === n) ? n : false;
}

/** Ano da URL, se há dados dele na base; undefined sem parâmetro; false se inválido. */
export async function anoValido(valor: string | null, recurso: string): Promise<number | undefined | false> {
  if (valor == null || valor === "") return undefined;
  const n = Number(valor);
  return (await anosDisponiveis(recurso)).includes(n) ? n : false;
}
