import { afterEach, describe, expect, it, vi } from "vitest";

/** origin.server read again from the environment, with NEXO_SITE_URL as given. */
async function loadOrigin(siteUrl?: string) {
  vi.resetModules();
  if (siteUrl !== undefined) vi.stubEnv("NEXO_SITE_URL", siteUrl);
  return import("~/infra/http/origin.server");
}

const post = (headers: Record<string, string>, url = "http://interno:3000/conta") => new Request(url, { method: "POST", headers });

afterEach(() => {
  vi.unstubAllEnvs();
});

describe("isSameOrigin", () => {
  it("accepts the site's own Origin", async () => {
    const { isSameOrigin } = await loadOrigin("https://nexo.exemplo.dev");
    expect(isSameOrigin(post({ Origin: "https://nexo.exemplo.dev" }))).toBe(true);
  });

  it("rejects a foreign Origin, even with the site's Referer", async () => {
    const { isSameOrigin } = await loadOrigin("https://nexo.exemplo.dev");
    expect(isSameOrigin(post({ Origin: "https://outro.exemplo" }))).toBe(false);
    expect(isSameOrigin(post({ Origin: "https://nexo.exemplo.dev.outro.exemplo" }))).toBe(false);
    expect(isSameOrigin(post({ Origin: "http://nexo.exemplo.dev" }))).toBe(false);
    expect(isSameOrigin(post({ Origin: "https://outro.exemplo", Referer: "https://nexo.exemplo.dev/conta" }))).toBe(false);
  });

  it("falls back to the Referer's origin when there is no Origin", async () => {
    const { isSameOrigin } = await loadOrigin("https://nexo.exemplo.dev");
    expect(isSameOrigin(post({ Referer: "https://nexo.exemplo.dev/conta/perfil?x=1" }))).toBe(true);
    expect(isSameOrigin(post({ Referer: "https://outro.exemplo/nexo.exemplo.dev" }))).toBe(false);
  });

  it("rejects a missing, malformed or opaque origin", async () => {
    const { isSameOrigin } = await loadOrigin("https://nexo.exemplo.dev");
    expect(isSameOrigin(post({}))).toBe(false);
    expect(isSameOrigin(post({ Referer: "não é url" }))).toBe(false);
    expect(isSameOrigin(post({ Origin: "null" }))).toBe(false);
    expect(isSameOrigin(post({ Origin: "null", Referer: "https://nexo.exemplo.dev/" }))).toBe(false);
    expect(isSameOrigin(post({ Origin: "" }))).toBe(false);
  });

  it("compares with the request's own origin when NEXO_SITE_URL is not set", async () => {
    const { isSameOrigin } = await loadOrigin("");
    expect(isSameOrigin(post({ Origin: "http://localhost:5173" }, "http://localhost:5173/conta"))).toBe(true);
    expect(isSameOrigin(post({ Origin: "http://localhost:3000" }, "http://localhost:5173/conta"))).toBe(false);
  });
});
