import { describe, expect, it } from "vitest";
import { externalLink, integer, pageAddress, routeId, select, withParameters } from "~/lib/url";

const input = (path: string) => new Request(`http://localhost${path}`);

describe("pageAddress", () => {
  it("document: returns the path and the search as they came", () => {
    expect(pageAddress(input("/conta/perfil?volta=%2Fconta"))).toEqual({ path: "/conta/perfil", search: "?volta=%2Fconta" });
  });

  it("client navigation: strips .data and _routes", () => {
    expect(pageAddress(input("/conta/perfil.data?_routes=routes%2Fconta%2Flayout"))).toEqual({ path: "/conta/perfil", search: "" });
    expect(pageAddress(input("/deputados.data?uf=SP&_routes=routes%2Fdeputados"))).toEqual({ path: "/deputados", search: "?uf=SP" });
  });

  it("root in client navigation", () => {
    expect(pageAddress(input("/_root.data"))).toEqual({ path: "/", search: "" });
  });
});

describe("externalLink", () => {
  it("accepts http and https addresses, normalized", () => {
    expect(externalLink("https://www.camara.leg.br/deputados/204554")).toBe("https://www.camara.leg.br/deputados/204554");
    expect(externalLink("http://exemplo.com")).toBe("http://exemplo.com/");
  });

  it("refuses other schemes, relative and malformed addresses", () => {
    for (const v of [
      "javascript:alert(1)",
      " JavaScript:alert(1)",
      "data:text/html,<script>alert(1)</script>",
      "ftp://exemplo.com",
      "/deputados",
      "exemplo.com",
      "http//x",
      "",
      null,
      undefined,
    ]) {
      expect(externalLink(v)).toBeUndefined();
    }
  });
});

describe("integer and routeId", () => {
  it("reads positive integers only", () => {
    expect(integer("42")).toBe(42);
    expect(integer(" 7 ")).toBe(7);
    for (const v of ["0", "-1", "1.5", "abc", "", "  ", "Infinity", "1e400", null, undefined]) expect(integer(v)).toBeUndefined();
  });

  it("routeId answers 404 for an id that is not a positive integer", () => {
    expect(routeId("204554")).toBe(204554);
    for (const v of ["abc", "0", "-3", "1.5", undefined]) expect(() => routeId(v)).toThrow(expect.objectContaining({ init: { status: 404 } }));
  });
});

describe("withParameters", () => {
  const current = new URLSearchParams("uf=SP&pagina=3&tipo=PL");

  it("replaces, removes and repeats parameters and goes back to page 1", () => {
    expect(withParameters(current, { uf: "RJ" })).toBe("?tipo=PL&uf=RJ");
    expect(withParameters(current, { uf: null, tipo: "" })).toBe("");
    expect(withParameters(current, { tipo: ["PL", "PEC"], ativo: false })).toBe("?uf=SP&tipo=PL&tipo=PEC");
  });

  it("keeps the page only when the change is the page itself", () => {
    expect(withParameters(current, { pagina: 4 })).toBe("?uf=SP&tipo=PL&pagina=4");
    expect(withParameters(current, { ordem: "nome", pagina: 1 })).toBe("?uf=SP&tipo=PL&ordem=nome&pagina=1");
  });
});

describe("select", () => {
  it("keeps only the given keys, repeated ones included, trimmed and without blanks", () => {
    const chosen = select(new URLSearchParams("tipo=PL&tipo=PEC&uf=%20SP%20&outro=1&ano="), ["tipo", "uf", "ano"]);
    expect(chosen.toString()).toBe("tipo=PL&tipo=PEC&uf=SP");
  });
});
