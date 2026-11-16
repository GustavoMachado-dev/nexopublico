import { describe, expect, it } from "vitest";
import { pageAddress } from "./url";

const input = (path: string) => new Request(`http://localhost${path}`);

describe("enderecoDaPagina", () => {
  it("documento: devolve o caminho e a busca como vieram", () => {
    expect(pageAddress(input("/conta/perfil?volta=%2Fconta"))).toEqual({ caminho: "/conta/perfil", busca: "?volta=%2Fconta" });
  });

  it("navegação pelo cliente: tira o .data e o _routes", () => {
    expect(pageAddress(input("/conta/perfil.data?_routes=routes%2Fconta%2Flayout"))).toEqual({ caminho: "/conta/perfil", busca: "" });
    expect(pageAddress(input("/deputados.data?uf=SP&_routes=routes%2Fdeputados"))).toEqual({ caminho: "/deputados", busca: "?uf=SP" });
  });

  it("raiz na navegação pelo cliente", () => {
    expect(pageAddress(input("/_root.data"))).toEqual({ caminho: "/", busca: "" });
  });
});
