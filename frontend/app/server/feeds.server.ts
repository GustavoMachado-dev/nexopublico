/*
 * Entradas dos feeds Atom. Chamadas compartilhadas (obterComCache, 15 min): quem lê o feed é um leitor de
 * feeds, não um visitante. Ids e temas validados; inexistente vira null (a rota responde 404).
 */
import { obterComCache } from "~/lib/api.server";
import type { EntradaAtom } from "~/lib/atom";
import { hojeEmBrasilia, somarDias } from "~/lib/datas";
import { data } from "~/lib/formato";
import type { Pagina } from "~/types/comum";
import type { Autoria, Perfil, VotoDeputado } from "~/types/deputados";
import type { Proposicao } from "~/types/proposicoes";
import type { Votacao } from "~/types/votacoes";
import { referencias, situacaoDados } from "./referencias.server";

const TTL = 900;
const ITENS = 50;

const resultado = (aprovada: boolean | null) => (aprovada == null ? "sem resultado registrado" : aprovada ? "aprovada" : "rejeitada");

/** As 50 votações mais recentes do Plenário, no ano que termina na votação mais recente da base. */
export async function feedVotacoes(site: string): Promise<EntradaAtom[]> {
  const ultima = (await situacaoDados().catch(() => null))?.datas.ultimaVotacao;
  const hoje = ultima && ultima < hojeEmBrasilia() ? ultima : hojeEmBrasilia();
  const pagina = await obterComCache<Pagina<Votacao>>("/api/votacoes", TTL, {
    orgao: "PLEN",
    dataInicio: somarDias(hoje, -364),
    dataFim: hoje,
    itens: ITENS,
  });
  return pagina.itens.map((v) => ({
    id: `votacao/${v.id}`,
    titulo: `${v.proposicao?.titulo ?? "Votação"}: ${resultado(v.aprovada)}`,
    link: `${site}/votacoes/${v.id}`,
    atualizado: v.data,
    conteudo:
      `${v.descricao} ` +
      (v.nominal && v.placar ? `Placar: Sim ${v.placar.sim ?? 0}, Não ${v.placar.nao ?? 0}, outros ${v.placar.outros ?? 0}.` : "Votação simbólica, sem voto individual.") +
      ` (${v.orgao}, ${data(v.data)})`,
  }));
}

/** Votos e proposições de autoria de um deputado, juntos; null se o deputado não existe. */
export async function feedDeputado(site: string, id: string): Promise<{ nome: string; entradas: EntradaAtom[] } | null> {
  if (!/^[1-9]\d{0,9}$/.test(id)) return null;
  try {
    const [perfil, votos, autorias] = await Promise.all([
      obterComCache<Perfil>(`/api/deputados/${id}`, TTL),
      obterComCache<Pagina<VotoDeputado>>(`/api/deputados/${id}/votacoes`, TTL, { itens: ITENS }),
      obterComCache<Pagina<Autoria>>(`/api/deputados/${id}/proposicoes`, TTL, { itens: ITENS }),
    ]);
    const deVotos: EntradaAtom[] = votos.itens.map((v) => ({
      id: `deputado/${id}/voto/${v.votacaoId}`,
      titulo: `Votou ${v.voto}: ${v.proposicao?.titulo ?? v.descricao.slice(0, 80)}`,
      link: `${site}/votacoes/${v.votacaoId}`,
      atualizado: v.data,
      categoria: "voto",
      conteudo:
        `${perfil.nome} votou ${v.voto}. ` +
        `Orientação do partido: ${v.orientacaoPartido ?? "não informada"}; do Governo: ${v.orientacaoGoverno ?? "não informada"}; ` +
        `resultado: ${resultado(v.aprovada)} (${v.orgao}, ${data(v.data)}).`,
    }));
    const deAutorias: EntradaAtom[] = autorias.itens
      .filter((a) => a.apresentacao)
      .map((a) => ({
        id: `deputado/${id}/proposicao/${a.proposicaoId}`,
        titulo: `${a.proponente ? "Apresentou" : "Coassinou"} ${a.titulo}`,
        link: `${site}/proposicoes/${a.proposicaoId}`,
        atualizado: a.apresentacao!,
        categoria: "proposicao",
        conteudo: `${a.ementa ?? a.titulo}${a.situacao ? ` Situação: ${a.situacao}.` : ""}`,
      }));
    const entradas = [...deVotos, ...deAutorias].sort((x, y) => y.atualizado.localeCompare(x.atualizado)).slice(0, ITENS);
    return { nome: perfil.nome, entradas };
  } catch {
    return null;
  }
}

/** Proposições apresentadas com um tema; null se o tema não existe. */
export async function feedTema(site: string, tema: string): Promise<{ nome: string; entradas: EntradaAtom[] } | null> {
  const { temas } = await referencias();
  const t = temas.find((x) => x.id === tema);
  if (!t) return null;
  const pagina = await obterComCache<Pagina<Proposicao>>("/api/proposicoes", TTL, { tema, ordenarPor: "apresentacao", itens: ITENS });
  return {
    nome: t.nome,
    entradas: pagina.itens
      .filter((p) => p.apresentacao)
      .map((p) => ({
        id: `proposicao/${p.id}`,
        titulo: p.titulo,
        link: `${site}/proposicoes/${p.id}`,
        atualizado: p.apresentacao!,
        conteudo: `${p.ementa ?? p.titulo}${p.primeiroAutor ? ` Autor: ${p.primeiroAutor}.` : ""}${p.situacao ? ` Situação: ${p.situacao}.` : ""}`,
      })),
  };
}
