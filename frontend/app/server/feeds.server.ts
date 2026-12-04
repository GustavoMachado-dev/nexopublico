/**
 * Atom feed entries. Shared calls (backend.getShared, 15 min): whoever reads the feed is a feed reader, not a
 * visitor. Ids and topics are validated; a nonexistent one becomes null (the route responds 404).
 *
 * @module ~/server/feeds.server
 * @layer application
 */
import { backend } from "~/infra/container.server";
import type { AtomEntry } from "~/lib/atom";
import { todayInBrasilia, addDays } from "~/lib/dates";
import { data } from "~/lib/format";
import type { Page } from "~/types/common";
import type { Authorship, Profile, DeputyVote } from "~/types/deputies";
import type { LegislativeProposal } from "~/types/proposals";
import type { VotingEvent } from "~/types/voting";
import { references, dataStatus } from "./references.server";

const TTL = 900;
const ITEMS = 50;

const result = (approved: boolean | null) => (approved == null ? "sem resultado registrado" : approved ? "aprovada" : "rejeitada");

/**
 * The 50 most recent Plenary voting events, in the year ending at the most recent voting event in the database.
 *
 * @endpoint GET /api/votacoes
 */
export async function votingFeed(site: string): Promise<AtomEntry[]> {
  const last = (await dataStatus().catch(() => null))?.datas.ultimaVotacao;
  const today = last && last < todayInBrasilia() ? last : todayInBrasilia();
  const page = await backend.getShared<Page<VotingEvent>>("/api/votacoes", TTL, {
    orgao: "PLEN",
    dataInicio: addDays(today, -364),
    dataFim: today,
    itens: ITEMS,
  });
  return page.itens.map((v) => ({
    id: `votacao/${v.id}`,
    title: `${v.proposicao?.titulo ?? "Votação"}: ${result(v.aprovada)}`,
    link: `${site}/votacoes/${v.id}`,
    updated: v.data,
    content:
      `${v.descricao} ` +
      (v.nominal && v.placar
        ? `Placar: Sim ${v.placar.sim ?? 0}, Não ${v.placar.nao ?? 0}, outros ${v.placar.outros ?? 0}.`
        : "Votação simbólica, sem voto individual.") +
      ` (${v.orgao}, ${data(v.data)})`,
  }));
}

/**
 * A deputy's votes and authored proposals, together; null if the deputy does not exist.
 *
 * @endpoint GET /api/deputados/{id}
 * @endpoint GET /api/deputados/{id}/votacoes
 * @endpoint GET /api/deputados/{id}/proposicoes
 */
export async function deputyFeed(site: string, id: string): Promise<{ name: string; entries: AtomEntry[] } | null> {
  if (!/^[1-9]\d{0,9}$/.test(id)) return null;
  try {
    const [profile, votes, authorships] = await Promise.all([
      backend.getShared<Profile>(`/api/deputados/${id}`, TTL),
      backend.getShared<Page<DeputyVote>>(`/api/deputados/${id}/votacoes`, TTL, { itens: ITEMS }),
      backend.getShared<Page<Authorship>>(`/api/deputados/${id}/proposicoes`, TTL, { itens: ITEMS }),
    ]);
    const fromVotes: AtomEntry[] = votes.itens.map((v) => ({
      id: `deputado/${id}/voto/${v.votacaoId}`,
      title: `Votou ${v.voto}: ${v.proposicao?.titulo ?? v.descricao.slice(0, 80)}`,
      link: `${site}/votacoes/${v.votacaoId}`,
      updated: v.data,
      category: "voto",
      content:
        `${profile.nome} votou ${v.voto}. ` +
        `Orientação do partido: ${v.orientacaoPartido ?? "não informada"}; do Governo: ${v.orientacaoGoverno ?? "não informada"}; ` +
        `resultado: ${result(v.aprovada)} (${v.orgao}, ${data(v.data)}).`,
    }));
    const fromAuthorships: AtomEntry[] = authorships.itens
      .filter((a) => a.apresentacao)
      .map((a) => ({
        id: `deputado/${id}/proposicao/${a.proposicaoId}`,
        title: `${a.proponente ? "Apresentou" : "Coassinou"} ${a.titulo}`,
        link: `${site}/proposicoes/${a.proposicaoId}`,
        updated: a.apresentacao!,
        category: "proposicao",
        content: `${a.ementa ?? a.titulo}${a.situacao ? ` Situação: ${a.situacao}.` : ""}`,
      }));
    const arrivals = [...fromVotes, ...fromAuthorships].sort((x, y) => y.updated.localeCompare(x.updated)).slice(0, ITEMS);
    return { name: profile.nome, entries: arrivals };
  } catch {
    return null;
  }
}

/**
 * Proposals presented with a topic; null if the topic does not exist.
 *
 * @endpoint GET /api/proposicoes
 */
export async function themeFeed(site: string, theme: string): Promise<{ name: string; entries: AtomEntry[] } | null> {
  const { temas: themes } = await references();
  const t = themes.find((x) => x.id === theme);
  if (!t) return null;
  const page = await backend.getShared<Page<LegislativeProposal>>("/api/proposicoes", TTL, { tema: theme, ordenarPor: "apresentacao", itens: ITEMS });
  return {
    name: t.nome,
    entries: page.itens
      .filter((p) => p.apresentacao)
      .map((p) => ({
        id: `proposicao/${p.id}`,
        title: p.titulo,
        link: `${site}/proposicoes/${p.id}`,
        updated: p.apresentacao!,
        content: `${p.ementa ?? p.titulo}${p.primeiroAutor ? ` Autor: ${p.primeiroAutor}.` : ""}${p.situacao ? ` Situação: ${p.situacao}.` : ""}`,
      })),
  };
}
