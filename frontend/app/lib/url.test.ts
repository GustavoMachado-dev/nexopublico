import { describe, expect, it } from "vitest";
import { enderecoDaPagina } from "./url";

const pedido = (caminho: string) => new Request(`http://localhost${caminho}`);

describe("enderecoDaPagina", () => {
  it("documento: devolve o caminho e a busca como vieram", () => {
    expect(enderecoDaPagina(pedido("/conta/perfil?volta=%2Fconta"))).toEqual({ caminho: "/conta/perfil", busca: "?volta=%2Fconta" });
  });

  it("navegação pelo cliente: tira o .data e o _routes", () => {
    expect(enderecoDaPagina(pedido("/conta/perfil.data?_routes=routes%2Fconta%2Flayout"))).toEqual({ caminho: "/conta/perfil", busca: "" });
    expect(enderecoDaPagina(pedido("/deputados.data?uf=SP&_routes=routes%2Fdeputados"))).toEqual({ caminho: "/deputados", busca: "?uf=SP" });
  });

  it("raiz na navegação pelo cliente", () => {
    expect(enderecoDaPagina(pedido("/_root.data"))).toEqual({ caminho: "/", busca: "" });
  });
});
