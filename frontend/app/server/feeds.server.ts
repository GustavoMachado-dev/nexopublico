/*
 * Entradas dos feeds Atom. Chamadas compartilhadas (obterComCache, 15 min): quem lê o feed é um leitor de
 * feeds, não um visitante. Ids e temas validados; inexistente vira null (a rota responde 404).
 */
import { getWithCache } from "~/lib/api.server";
import type { AtomEntry } from "~/lib/atom";
import { todayInBrasilia, addDays } from "~/lib/datas";
import { data } from "~/lib/formato";
import type { Page } from "~/types/comum";
import type { Authorship, Profile, DeputyVote } from "~/types/deputados";
import type { LegislativeProposal } from "~/types/proposicoes";
import type { VotingEvent } from "~/types/votacoes";
import { references, dataStatus } from "./referencias.server";

const TTL = 900;
const ITEMS = 50;

const result = (approved: boolean | null) => (approved == null ? "sem resultado registrado" : approved ? "aprovada" : "rejeitada");

/** As 50 votações mais recentes do Plenário, no ano que termina na votação mais recente da base. */
export async function votingFeed(site: string): Promise<AtomEntry[]> {
  const last = (await dataStatus().catch(() => null))?.datas.ultimaVotacao;
  const today = last && last < todayInBrasilia() ? last : todayInBrasilia();
  const page = await getWithCache<Page<VotingEvent>>("/api/votacoes", TTL, {
    orgao: "PLEN",
    dataInicio: addDays(today, -364),
    dataFim: today,
    itens: ITEMS,
  });
  return page.itens.map((v) => ({
    id: `votacao/${v.id}`,
    titulo: `${v.proposicao?.titulo ?? "Votação"}: ${result(v.aprovada)}`,
    link: `${site}/votacoes/${v.id}`,
    atualizado: v.data,
    conteudo:
      `${v.descricao} ` +
      (v.nominal && v.placar ? `Placar: Sim ${v.placar.sim ?? 0}, Não ${v.placar.nao ?? 0}, outros ${v.placar.outros ?? 0}.` : "Votação simbólica, sem voto individual.") +
      ` (${v.orgao}, ${data(v.data)})`,
  }));
}

/** Votos e proposições de autoria de um deputado, juntos; null se o deputado não existe. */
export async function deputyFeed(site: string, id: string): Promise<{ nome: string; entradas: AtomEntry[] } | null> {
  if (!/^[1-9]\d{0,9}$/.test(id)) return null;
  try {
    const [profile, votes, authorships] = await Promise.all([
      getWithCache<Profile>(`/api/deputados/${id}`, TTL),
      getWithCache<Page<DeputyVote>>(`/api/deputados/${id}/votacoes`, TTL, { itens: ITEMS }),
      getWithCache<Page<Authorship>>(`/api/deputados/${id}/proposicoes`, TTL, { itens: ITEMS }),
    ]);
    const fromVotes: AtomEntry[] = votes.itens.map((v) => ({
      id: `deputado/${id}/voto/${v.votacaoId}`,
      titulo: `Votou ${v.voto}: ${v.proposicao?.titulo ?? v.descricao.slice(0, 80)}`,
      link: `${site}/votacoes/${v.votacaoId}`,
      atualizado: v.data,
      categoria: "voto",
      conteudo:
        `${profile.nome} votou ${v.voto}. ` +
        `Orientação do partido: ${v.orientacaoPartido ?? "não informada"}; do Governo: ${v.orientacaoGoverno ?? "não informada"}; ` +
        `resultado: ${result(v.aprovada)} (${v.orgao}, ${data(v.data)}).`,
    }));
    const fromAuthorships: AtomEntry[] = authorships.itens
      .filter((a) => a.apresentacao)
      .map((a) => ({
        id: `deputado/${id}/proposicao/${a.proposicaoId}`,
        titulo: `${a.proponente ? "Apresentou" : "Coassinou"} ${a.titulo}`,
        link: `${site}/proposicoes/${a.proposicaoId}`,
        atualizado: a.apresentacao!,
        categoria: "proposicao",
        conteudo: `${a.ementa ?? a.titulo}${a.situacao ? ` Situação: ${a.situacao}.` : ""}`,
      }));
    const arrivals = [...fromVotes, ...fromAuthorships].sort((x, y) => y.atualizado.localeCompare(x.atualizado)).slice(0, ITEMS);
    return { nome: profile.nome, entradas: arrivals };
  } catch {
    return null;
  }
}

/** Proposições apresentadas com um tema; null se o tema não existe. */
export async function themeFeed(site: string, theme: string): Promise<{ nome: string; entradas: AtomEntry[] } | null> {
  const { temas: themes } = await references();
  const t = themes.find((x) => x.id === theme);
  if (!t) return null;
  const page = await getWithCache<Page<LegislativeProposal>>("/api/proposicoes", TTL, { tema: theme, ordenarPor: "apresentacao", itens: ITEMS });
  return {
    nome: t.nome,
    entradas: page.itens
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
