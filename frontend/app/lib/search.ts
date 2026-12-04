/**
 * Global search results: the groups shown, their order and the conversion of the API response into links.
 *
 * @module ~/lib/search
 * @layer shared
 */
import type { Search } from "~/types/references";
import type { Item } from "~/types/common";

/** Global search groups, in display order, with each result's link. */
export const SEARCH_GROUPS = [
  { key: "deputados", title: "Deputados", href: (i: Item) => `/deputados/${i.id}` },
  { key: "proposicoes", title: "Proposições", href: (i: Item) => `/proposicoes/${i.id}` },
  { key: "partidos", title: "Partidos", href: (i: Item) => `/partidos/${i.id}` },
  { key: "orgaos", title: "Comissões e órgãos", href: (i: Item) => `/orgaos/${i.id}` },
  { key: "frentes", title: "Frentes parlamentares", href: (i: Item) => `/frentes/${i.id}` },
  { key: "fornecedores", title: "Fornecedores", href: (i: Item) => `/fornecedores/${i.id}` },
] as const satisfies readonly { key: keyof Omit<Search, "texto">; title: string; href: (i: Item) => string }[];

/** One global search suggestion: group, link, title and detail. */
export type SearchResult = { group: string; href: string; title: string; detail: string | null };

/** Flattens the groups into one list (for arrow-key navigation), keeping the group order. */
export function searchResults(search: Search | null | undefined): SearchResult[] {
  if (!search) return [];
  return SEARCH_GROUPS.flatMap((g) =>
    (search[g.key] ?? []).map((i) => ({
      group: g.title,
      href: g.href(i),
      // Deputy: name + party-state; proposal: "PL 1/2024" + summary (ementa); others: acronym + name.
      title: g.key === "deputados" ? i.nome : (i.sigla ?? i.nome),
      detail: g.key === "deputados" ? i.sigla : i.sigla ? i.nome : null,
    })),
  );
}
