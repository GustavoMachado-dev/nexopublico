import { describe, expect, it } from "vitest";
import { groupSuggestions, suggestionCount } from "~/components/global-search";

const result = (group: string, href: string) => ({ group, href, title: href, detail: null });

describe("groupSuggestions", () => {
  it("groups consecutive suggestions and keeps each group's first index in the flat list", () => {
    const groups = groupSuggestions([result("Deputados", "/a"), result("Deputados", "/b"), result("Partidos", "/c")]);
    expect(groups.map((g) => [g.title, g.first, g.items.length])).toEqual([
      ["Deputados", 0, 2],
      ["Partidos", 2, 1],
    ]);
  });

  it("returns no group for no suggestion", () => {
    expect(groupSuggestions([])).toEqual([]);
  });
});

describe("suggestionCount", () => {
  it("agrees in number", () => {
    expect(suggestionCount(1)).toBe("1 sugestão");
    expect(suggestionCount(4)).toBe("4 sugestões");
  });
});
