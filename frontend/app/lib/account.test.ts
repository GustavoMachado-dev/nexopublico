import { describe, expect, it } from "vitest";
import { SESSION_COOKIE, sessionToken, safeReturnTo } from "./account.server";

const withCookie = (cookie: string) => new Request("http://localhost/", { headers: { Cookie: cookie } });

describe("sessionToken", () => {
  it("reads the token among other cookies", () => {
    const token = "a".repeat(43);
    expect(sessionToken(withCookie(`x=1; ${SESSION_COOKIE}=${token}; y=2`))).toBe(token);
  });

  it("rejects a token with an unexpected format or a missing one", () => {
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=curto`))).toBeNull();
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=${"a".repeat(30)};"`.replace(";\"", "%00")))).toBeNull();
    expect(sessionToken(new Request("http://localhost/"))).toBeNull();
  });
});

describe("safeReturnTo", () => {
  it("accepts paths of the site itself", () => {
    expect(safeReturnTo("/deputados/1?ano=2025")).toBe("/deputados/1?ano=2025");
  });

  it("replaces with /conta anything that could lead to another site", () => {
    for (const v of ["//exemplo.com", "https://exemplo.com", "/\\exemplo.com", "conta", "", null, undefined]) {
      expect(safeReturnTo(v)).toBe("/conta");
    }
  });
});
