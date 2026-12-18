import { afterEach, describe, expect, it, vi } from "vitest";
import { resetSingletons } from "~/core/singleton";
import { MAX_FORM_BYTES, SESSION_COOKIE, clearedSessionCookie, readForm, sessionCookie, sessionToken, safeReturnTo } from "~/lib/account.server";

const post = vi.fn<(path: string, body: unknown) => Promise<Response>>();

vi.mock("~/infra/container.server", () => {
  const silent = { debug() {}, info() {}, warn() {}, error() {}, child: (): unknown => silent };
  return { logger: silent, backend: { internal: { post: (path: string, body: unknown) => post(path, body) } } };
});

/** account.server read again from the environment, with accounts on and the site at NEXO_SITE_URL. */
async function loadAccount() {
  vi.resetModules();
  resetSingletons();
  vi.stubEnv("NEXO_CONTAS", "true");
  vi.stubEnv("NEXO_SITE_URL", "https://nexo.exemplo.dev");
  return import("~/lib/account.server");
}

afterEach(() => {
  vi.unstubAllEnvs();
  post.mockReset();
});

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

const TOKEN = "t".repeat(43);
const signedIn = (path = "/conta", token = TOKEN) =>
  new Request(`https://nexo.exemplo.dev${path}`, { headers: { Cookie: `${SESSION_COOKIE}=${token}` } });
const user = { id: 1, email: "pessoa@exemplo.dev", nome: "Pessoa" };

describe("sessionCookie", () => {
  it("is HttpOnly, Secure, SameSite=Lax, for the whole site and 30 days; the cleared one expires now", () => {
    const parts = sessionCookie(TOKEN).split("; ");
    expect(parts[0]).toBe(`${SESSION_COOKIE}=${TOKEN}`);
    expect(parts.slice(1).sort()).toEqual(["HttpOnly", "Max-Age=2592000", "Path=/", "SameSite=Lax", "Secure"]);
    expect(clearedSessionCookie()).toMatch(new RegExp(`^${SESSION_COOKIE}=; .*Max-Age=0`));
  });
});

describe("requireSameOrigin", () => {
  it("lets the site's own POST through and refuses another origin with 403", async () => {
    const account = await loadAccount();
    const from = (origin: string) => new Request("http://interno:3000/conta/perfil", { method: "POST", headers: { Origin: origin } });
    expect(() => account.requireSameOrigin(from("https://nexo.exemplo.dev"))).not.toThrow();
    expect(() => account.requireSameOrigin(from("https://outro.exemplo"))).toThrow(expect.objectContaining({ init: { status: 403 } }));
    expect(() => account.requireSameOrigin(new Request("http://interno:3000/conta", { method: "POST" }))).toThrow(
      expect.objectContaining({ init: { status: 403 } }),
    );
  });
});

describe("keepSession", () => {
  const page = async () => new Response("<html></html>");

  it("leaves a response without a session cookie untouched", async () => {
    const account = await loadAccount();
    const reply = await account.keepSession(new Request("https://nexo.exemplo.dev/"), page);
    expect(reply.headers.has("Cache-Control")).toBe(false);
    expect(reply.headers.has("Set-Cookie")).toBe(false);
  });

  it("makes a page with a session cookie private and no-store, and renews a valid session", async () => {
    const account = await loadAccount();
    post.mockResolvedValue(Response.json(user));
    const request = signedIn();
    const reply = await account.keepSession(request, async () => {
      expect(await account.requestUser(request)).toEqual(user);
      return page();
    });
    expect(post).toHaveBeenCalledWith("/interno/conta/sessao", { sessao: TOKEN });
    expect(reply.headers.get("Cache-Control")).toBe("private, no-store");
    expect(reply.headers.get("Set-Cookie")).toBe(sessionCookie(TOKEN));
  });

  it("deletes the cookie of a token the backend rejected, and of one in a format it never issues", async () => {
    const account = await loadAccount();
    post.mockResolvedValue(Response.json({ title: "Sessão inválida" }, { status: 401 }));
    const request = signedIn();
    const reply = await account.keepSession(request, async () => {
      expect(await account.requestUser(request)).toBeNull();
      return page();
    });
    expect(reply.headers.get("Set-Cookie")).toBe(clearedSessionCookie());

    const forged = await account.keepSession(signedIn("/", "curto"), page);
    expect(forged.headers.get("Cache-Control")).toBe("private, no-store");
    expect(forged.headers.get("Set-Cookie")).toBe(clearedSessionCookie());
  });

  it("keeps the cookie when the backend is down, and keeps a Set-Cookie the action wrote", async () => {
    const account = await loadAccount();
    post.mockRejectedValue(new Error("backend fora"));
    const request = signedIn();
    const reply = await account.keepSession(request, async () => {
      await account.requestUser(request);
      return page();
    });
    expect(reply.headers.has("Set-Cookie")).toBe(false);

    const signOut = await account.keepSession(signedIn(), async () => new Response(null, { headers: { "Set-Cookie": "saiu=1" } }));
    expect(signOut.headers.get("Set-Cookie")).toBe("saiu=1");
  });
});

describe("requireUser", () => {
  it("redirects to /entrar with the requested page, encoded, as volta", async () => {
    const account = await loadAccount();
    const thrown = await account
      .requireUser(new Request("https://nexo.exemplo.dev/conta/seguindo.data?tipo=deputado&x=1&_routes=r"))
      .catch((e: unknown) => e);
    expect(thrown).toBeInstanceOf(Response);
    expect((thrown as Response).status).toBe(302);
    expect((thrown as Response).headers.get("Location")).toBe(`/entrar?volta=${encodeURIComponent("/conta/seguindo?tipo=deputado&x=1")}`);
  });

  it("returns the user and the token of a valid session", async () => {
    const account = await loadAccount();
    post.mockResolvedValue(Response.json(user));
    expect(await account.requireUser(signedIn())).toEqual({ user, token: TOKEN });
  });
});
