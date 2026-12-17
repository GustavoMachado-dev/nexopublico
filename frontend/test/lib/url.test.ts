import { describe, expect, it } from "vitest";
import { pageAddress } from "~/lib/url";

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
