import type { Search } from "~/types/referencias";
import type { Item } from "~/types/comum";

/** Grupos da busca global, na ordem em que aparecem, com o link de cada resultado. */
export const SEARCH_GROUPS = [
  { chave: "deputados", titulo: "Deputados", href: (i: Item) => `/deputados/${i.id}` },
  { chave: "proposicoes", titulo: "Proposições", href: (i: Item) => `/proposicoes/${i.id}` },
  { chave: "partidos", titulo: "Partidos", href: (i: Item) => `/partidos/${i.id}` },
  { chave: "orgaos", titulo: "Comissões e órgãos", href: (i: Item) => `/orgaos/${i.id}` },
  { chave: "frentes", titulo: "Frentes parlamentares", href: (i: Item) => `/frentes/${i.id}` },
  { chave: "fornecedores", titulo: "Fornecedores", href: (i: Item) => `/fornecedores/${i.id}` },
] as const satisfies readonly { chave: keyof Omit<Search, "texto">; titulo: string; href: (i: Item) => string }[];

export type SearchResult = { grupo: string; href: string; titulo: string; detalhe: string | null };

/** Achata os grupos em uma lista (para navegar com as setas), mantendo a ordem dos grupos. */
export function searchResults(search: Search | null | undefined): SearchResult[] {
  if (!search) return [];
  return SEARCH_GROUPS.flatMap((g) =>
    (search[g.chave] ?? []).map((i) => ({
      grupo: g.titulo,
      href: g.href(i),
      // Deputado: nome + partido-UF; proposição: "PL 1/2024" + ementa; demais: sigla + nome.
      titulo: g.chave === "deputados" ? i.nome : (i.sigla ?? i.nome),
      detalhe: g.chave === "deputados" ? i.sigla : i.sigla ? i.nome : null,
    })),
  );
}
