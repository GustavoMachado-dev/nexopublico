/**
 * Types of the account routes (/interno/conta, called by the site's server).
 *
 * @module ~/types/account
 * @layer contract
 */
import type { VotingOutcome } from "./common";

/** Account profile; `nascimento` as YYYY-MM-DD; `perfil`: one of the values in PROFILES (lib/profile.ts). */
export type AccountProfile = { nome: string; nascimento: string; uf: string; perfil: string };

/**
 * `perfil` null: account created before profiles existed. `aceitePendente`: the account has not accepted the current
 * version of the terms. In both cases, the account area leads to the profile form before anything else.
 */
export type AccountUser = {
  id: number;
  email: string;
  criadoEm: string;
  perfil: AccountProfile | null;
  aceitePendente: boolean;
  aceiteVersao: string | null;
  aceiteEm: string | null;
};

/** Account that still needs to complete its profile or accept the current terms. */
export const incompleteAccount = (u: AccountUser) => !u.perfil || u.aceitePendente;

/** The token stays in the cookie; it never goes to the page. */
export type OpenSession = { sessao: string; expiraEm: string; usuario: AccountUser };

/** An active session of the account, as the sessions page lists it. */
export type ListedSession = { id: string; descricao: string | null; criadaEm: string; expiraEm: string; atual: boolean };

/** Items an account can follow; their news show up on the following page (there are no alert e-mails). */
export type FollowTargetType = "DEPUTADO" | "PROPOSICAO" | "TEMA" | "PLENARIO";

/** What a news item is: a deputy's vote, an authorship, a new proposal of a theme, a proceeding or a voting event. */
export type FollowNewsKind = "VOTO" | "AUTORIA" | "COAUTORIA" | "PROPOSICAO" | "TRAMITACAO" | "VOTACAO";

/**
 * A recent fact of a followed item, in parts. `texto`: the whole fact as one sentence. `titulo`: the proposal
 * ("PL 5826/2026") or the proceeding's kind; null when there is none. `resumo`: ementa, description or dispatch, in
 * full. `voto`: only in VOTO. `resultado`: null when unknown or not a vote. `orgao`: acronym of the body.
 * `caminho`: the site page with the fact.
 */
export type FollowNews = {
  data: string;
  tipo: FollowNewsKind;
  texto: string;
  titulo: string | null;
  resumo: string | null;
  voto: string | null;
  resultado: VotingOutcome | null;
  orgao: string | null;
  caminho: string;
};

/**
 * `alvo`: the Chamber's id; empty for the Plenary. `nome`: null if the item no longer exists in the database.
 * `sexo`: the deputy's sex as the Chamber publishes it, for the title; null for the other kinds. `novidades`: the
 * most recent first.
 */
export type FollowedItem = {
  tipo: FollowTargetType;
  alvo: string;
  nome: string | null;
  sexo: "M" | "F" | null;
  desde: string;
  novidades: FollowNews[];
};

/** Followed items, each with its news, and the limit of items. */
export type Following = { itens: FollowedItem[]; maximo: number };

/** Personal API key, without the secret; `prefixo`: start of the key, to recognize it. */
export type AccountApiKey = { id: number; nome: string; prefixo: string; criadaEm: string; ultimoUso: string | null };

/** Usage of the account's API keys (usage dashboard). */
export type DailyUsage = { dia: string; requisicoes: number };
/** Daily request counts of one API key. */
export type KeyUsage = { id: number; nome: string; prefixo: string; total: number; serie: DailyUsage[] };
/** API usage of the account's keys over the last days. */
export type AccountUsage = { dias: number; total: number; chaves: KeyUsage[] };
