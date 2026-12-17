import { afterEach, describe, expect, it, vi } from "vitest";

vi.mock("~/infra/container.server", () => {
  const silent = { debug() {}, info() {}, warn() {}, error() {}, child: (): unknown => silent };
  return { logger: silent, backend: {} };
});

/** turnstile.server read again from the environment, with or without the keys. */
async function loadTurnstile(on: boolean) {
  vi.resetModules();
  vi.stubEnv("NEXO_TURNSTILE_CHAVE", on ? "chave-do-site" : "");
  vi.stubEnv("NEXO_TURNSTILE_SEGREDO", on ? "segredo" : "");
  return import("~/lib/turnstile.server");
}

const answered = (answer = "resposta-do-widget") => {
  const f = new FormData();
  f.set("cf-turnstile-response", answer);
  return f;
};

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

describe("passedTurnstile", () => {
  it("lets every form through when Turnstile is off", async () => {
    const turnstile = await loadTurnstile(false);
    expect(turnstile.turnstileSiteKey()).toBeNull();
    expect(await turnstile.passedTurnstile(new FormData())).toBe(true);
  });

  it("asks Cloudflare with the secret and the answer, and follows its verdict", async () => {
    const turnstile = await loadTurnstile(true);
    const fetch = vi.fn(async (_url: string | URL | Request, init?: RequestInit) => {
      const body = init?.body as URLSearchParams;
      return Response.json({ success: body.get("secret") === "segredo" && body.get("response") === "resposta-do-widget" });
    });
    vi.stubGlobal("fetch", fetch);
    expect(turnstile.turnstileSiteKey()).toBe("chave-do-site");
    expect(await turnstile.passedTurnstile(answered())).toBe(true);
    expect(await turnstile.passedTurnstile(answered("outra"))).toBe(false);
    expect(fetch.mock.calls[0][0]).toBe("https://challenges.cloudflare.com/turnstile/v0/siteverify");
  });

  it("refuses a form without an answer, without asking Cloudflare", async () => {
    const turnstile = await loadTurnstile(true);
    const fetch = vi.fn();
    vi.stubGlobal("fetch", fetch);
    expect(await turnstile.passedTurnstile(new FormData())).toBe(false);
    expect(await turnstile.passedTurnstile(answered("x".repeat(3000)))).toBe(false);
    expect(fetch).not.toHaveBeenCalled();
  });

  it("refuses the form when Cloudflare cannot be reached", async () => {
    const turnstile = await loadTurnstile(true);
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("fetch failed")));
    expect(await turnstile.passedTurnstile(answered())).toBe(false);
  });
});
