import { describe, expect, it } from "vitest";
import { linkPermanente } from "./link-permanente";

const SITE = "https://nexopub.gfmachado.dev.br";

describe("linkPermanente", () => {
  it("acrescenta os valores efetivos dos parâmetros ausentes", () => {
    expect(linkPermanente(SITE, "/deputados/220593", new URLSearchParams(), { legislatura: 57 })).toBe(
      `${SITE}/deputados/220593?legislatura=57`,
    );
  });

  it("mantém o valor da URL quando ele existe", () => {
    expect(linkPermanente(SITE, "/gastos", new URLSearchParams("ano=2024"), { ano: 2025 })).toBe(`${SITE}/gastos?ano=2024`);
  });

  it("ordena os parâmetros e omite os vazios", () => {
    const atuais = new URLSearchParams("uf=SP&categoria=&ano=2024");
    expect(linkPermanente(SITE, "/gastos", atuais, { partido: null, mes: undefined })).toBe(`${SITE}/gastos?ano=2024&uf=SP`);
  });

  it("preserva parâmetros repetidos", () => {
    expect(linkPermanente(SITE, "/proposicoes", new URLSearchParams("tipo=PL&tipo=PEC"))).toBe(`${SITE}/proposicoes?tipo=PL&tipo=PEC`);
  });

  it("sem parâmetros, só o caminho", () => {
    expect(linkPermanente(SITE, "/sobre", new URLSearchParams())).toBe(`${SITE}/sobre`);
  });
});
