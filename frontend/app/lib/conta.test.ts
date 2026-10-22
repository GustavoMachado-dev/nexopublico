import { describe, expect, it } from "vitest";
import { COOKIE_SESSAO, tokenDaSessao, voltaSegura } from "./conta.server";

const comCookie = (cookie: string) => new Request("http://localhost/", { headers: { Cookie: cookie } });

describe("tokenDaSessao", () => {
  it("lê o token entre outros cookies", () => {
    const token = "a".repeat(43);
    expect(tokenDaSessao(comCookie(`x=1; ${COOKIE_SESSAO}=${token}; y=2`))).toBe(token);
  });

  it("recusa token com formato inesperado ou ausente", () => {
    expect(tokenDaSessao(comCookie(`${COOKIE_SESSAO}=curto`))).toBeNull();
    expect(tokenDaSessao(comCookie(`${COOKIE_SESSAO}=${"a".repeat(30)};"`.replace(";\"", "%00")))).toBeNull();
    expect(tokenDaSessao(new Request("http://localhost/"))).toBeNull();
  });
});

describe("voltaSegura", () => {
  it("aceita caminhos do próprio site", () => {
    expect(voltaSegura("/deputados/1?ano=2025")).toBe("/deputados/1?ano=2025");
  });

  it("troca por /conta o que poderia levar a outro site", () => {
    for (const v of ["//exemplo.com", "https://exemplo.com", "/\\exemplo.com", "conta", "", null, undefined]) {
      expect(voltaSegura(v)).toBe("/conta");
    }
  });
});
