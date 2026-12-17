import { describe, expect, it } from "vitest";
import { MAX_FORM_BYTES, SESSION_COOKIE, readForm, sessionToken, safeReturnTo } from "~/lib/account.server";

const withCookie = (cookie: string) => new Request("http://localhost/", { headers: { Cookie: cookie } });

describe("sessionToken", () => {
  it("reads the token among other cookies", () => {
    const token = "a".repeat(43);
    expect(sessionToken(withCookie(`x=1; ${SESSION_COOKIE}=${token}; y=2`))).toBe(token);
  });

  it("rejects a token with an unexpected format or a missing one", () => {
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=curto`))).toBeNull();
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=${"a".repeat(30)};"`.replace(';"', "%00")))).toBeNull();
    expect(sessionToken(new Request("http://localhost/"))).toBeNull();
  });

  it("accepts only the 43 characters of the tokens the backend issues", () => {
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=${"a".repeat(20)}`))).toBeNull();
    expect(sessionToken(withCookie(`${SESSION_COOKIE}=${"a".repeat(44)}`))).toBeNull();
  });
});

describe("readForm", () => {
  const form = "application/x-www-form-urlencoded";
  const post = (body: BodyInit, type = form) => new Request("http://localhost/", { method: "POST", body, headers: { "Content-Type": type } });
  const big = `a=${"x".repeat(MAX_FORM_BYTES)}`;

  it("reads the fields of a form", async () => {
    const f = await readForm(post("senha=abc&volta=%2Fpainel"));
    expect([f.get("senha"), f.get("volta")]).toEqual(["abc", "/painel"]);
  });

  it("refuses a body above 64 KB with 413, with or without Content-Length", async () => {
    await expect(readForm(post(big))).rejects.toMatchObject({ init: { status: 413 } });
    const stream = new ReadableStream<Uint8Array>({
      start(controller) {
        controller.enqueue(new TextEncoder().encode(big));
        controller.close();
      },
    });
    const chunked = new Request("http://localhost/", {
      method: "POST",
      body: stream,
      headers: { "Content-Type": form },
      duplex: "half",
    } as RequestInit);
    expect(chunked.headers.get("Content-Length")).toBeNull();
    await expect(readForm(chunked)).rejects.toMatchObject({ init: { status: 413 } });
  });

  it("gives an empty form for a body that is not a form or no body at all", async () => {
    expect([...(await readForm(post("{}", "application/json"))).keys()]).toEqual([]);
    expect([...(await readForm(new Request("http://localhost/", { method: "POST" }))).keys()]).toEqual([]);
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
