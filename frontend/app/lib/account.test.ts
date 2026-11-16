import { describe, expect, it } from "vitest";
import { SESSION_COOKIE, sessionToken, safeReturnTo } from "./account.server";

const withCookie = (cookie: string) => new Request("http://localhost/", { headers: { Cookie: cookie } });

describe("tokenDaSessao", () => {
  it("lê o token entre outros cookies", () => {
    const token = "a".repeat(43);
    expect(sessionToken(withCookie(`x=1; ${SESSION_COOKIE}=${token}; y=2`))).toBe(token);
  });

  it("recusa token com formato inesperado ou ausente", () => {
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=curto`))).toBeNull();
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=${"a".repeat(30)};"`.replace(";\"", "%00")))).toBeNull();
    expect(sessionToken(new Request("http://localhost/"))).toBeNull();
  });
});

describe("voltaSegura", () => {
  it("aceita caminhos do próprio site", () => {
    expect(safeReturnTo("/deputados/1?ano=2025")).toBe("/deputados/1?ano=2025");
  });

  it("troca por /conta o que poderia levar a outro site", () => {
    for (const v of ["//exemplo.com", "https://exemplo.com", "/\\exemplo.com", "conta", "", null, undefined]) {
      expect(safeReturnTo(v)).toBe("/conta");
    }
  });
});
