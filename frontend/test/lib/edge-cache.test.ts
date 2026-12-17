import { afterEach, describe, expect, it, vi } from "vitest";

/** edge-cache.server read again from the environment, with NEXO_CACHE_BORDA as given. */
async function loadEdgeCache(seconds?: string) {
  vi.resetModules();
  if (seconds !== undefined) vi.stubEnv("NEXO_CACHE_BORDA", seconds);
  return import("~/lib/edge-cache.server");
}

const page = (init?: ResponseInit) => async () => new Response("<html></html>", { status: 200, ...init });
const get = (url = "http://localhost/deputados") => new Request(url);

afterEach(() => {
  vi.unstubAllEnvs();
});

describe("cacheAtEdge", () => {
  it("lets the CDN keep a public page for NEXO_CACHE_BORDA seconds and makes browsers revalidate", async () => {
    const { cacheAtEdge } = await loadEdgeCache("3600");
    const reply = await cacheAtEdge(get(), page());
    expect(reply.headers.get("Cache-Control")).toBe("public, max-age=0, s-maxage=3600, stale-while-revalidate=600");
  });

  it("leaves a successful page without Cache-Control when the edge cache is off", async () => {
    const { cacheAtEdge } = await loadEdgeCache();
    const reply = await cacheAtEdge(get(), page());
    expect(reply.headers.has("Cache-Control")).toBe(false);
  });

  it("never lets a proxy keep an error or a load-shedding 503, with or without the edge cache", async () => {
    for (const seconds of [undefined, "3600"]) {
      const { cacheAtEdge } = await loadEdgeCache(seconds);
      for (const status of [404, 500, 503]) {
        const reply = await cacheAtEdge(get(), page({ status }));
        expect(reply.headers.get("Cache-Control")).toBe("no-store");
      }
    }
  });

  it("keeps the Cache-Control a route already set (panel, files, a proposal waiting for the Chamber)", async () => {
    const { cacheAtEdge } = await loadEdgeCache("3600");
    const reply = await cacheAtEdge(get(), page({ headers: { "Cache-Control": "private, no-store" } }));
    expect(reply.headers.get("Cache-Control")).toBe("private, no-store");
  });

  it("leaves a 304 as it is: a cache copies its headers onto the stored response", async () => {
    const { cacheAtEdge } = await loadEdgeCache("3600");
    const reply = await cacheAtEdge(get(), async () => new Response(null, { status: 304, headers: { ETag: 'W/"x"' } }));
    expect(reply.headers.has("Cache-Control")).toBe(false);
  });

  it("does not share a response that sets a cookie or answers a form", async () => {
    const { cacheAtEdge } = await loadEdgeCache("3600");
    const withCookie = await cacheAtEdge(get(), page({ headers: { "Set-Cookie": "nexo=1" } }));
    expect(withCookie.headers.has("Cache-Control")).toBe(false);
    const post = await cacheAtEdge(new Request("http://localhost/entrar", { method: "POST" }), page());
    expect(post.headers.has("Cache-Control")).toBe(false);
  });
});
