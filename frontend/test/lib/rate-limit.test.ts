import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { resetSingletons } from "~/core/singleton";

vi.mock("~/infra/container.server", () => {
  const silent = { debug() {}, info() {}, warn() {}, error() {}, child: (): unknown => silent };
  return { logger: silent };
});

/** rate-limit.server read again from the environment, with fresh buckets and the given variables. */
async function loadLimit(env: Record<string, string> = { NEXO_CABECALHO_IP: "X-Real-IP" }) {
  vi.resetModules();
  resetSingletons();
  for (const [name, value] of Object.entries(env)) vi.stubEnv(name, value);
  return import("~/lib/rate-limit.server");
}

const page = (ip?: string, init: RequestInit = {}, path = "/deputados") =>
  new Request(`http://localhost${path}`, { ...init, headers: ip ? { "X-Real-IP": ip } : {} });

/** One request through both middlewares: the status the page would get and what rejectIfLimited threw. */
async function visit(limit: Awaited<ReturnType<typeof loadLimit>>, request: Request) {
  let thrown: unknown;
  const reply = await limit.limitPages(request, async () => {
    try {
      limit.rejectIfLimited(request);
      return new Response("ok");
    } catch (e) {
      thrown = e;
      return new Response("limite", { status: 429 });
    }
  });
  return { reply, thrown: thrown as { data: { status: number; retryAfter: number }; init: ResponseInit } | undefined };
}

beforeEach(() => {
  vi.useFakeTimers();
  vi.setSystemTime(new Date("2026-12-17T12:00:00Z"));
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllEnvs();
  resetSingletons();
});

describe("limitPages and rejectIfLimited", () => {
  it("lets a burst of 30 pages through and rejects the 31st with a 429, Retry-After and no-store", async () => {
    const limit = await loadLimit();
    for (let i = 0; i < 30; i++) expect((await visit(limit, page("203.0.113.7"))).reply.status).toBe(200);

    const { reply, thrown } = await visit(limit, page("203.0.113.7"));
    expect(thrown?.init.status).toBe(429);
    expect(thrown?.data).toMatchObject({ status: 429, retryAfter: 1 });
    expect(reply.headers.get("Retry-After")).toBe("1");
    expect(reply.headers.get("Cache-Control")).toBe("no-store");
  });

  it("refills one page per second at the default 60 per minute", async () => {
    const limit = await loadLimit();
    for (let i = 0; i < 30; i++) await visit(limit, page("203.0.113.7"));
    expect((await visit(limit, page("203.0.113.7"))).thrown).toBeDefined();

    vi.advanceTimersByTime(1000);
    expect((await visit(limit, page("203.0.113.7"))).thrown).toBeUndefined();
    expect((await visit(limit, page("203.0.113.7"))).thrown).toBeDefined();

    vi.advanceTimersByTime(60_000);
    for (let i = 0; i < 30; i++) expect((await visit(limit, page("203.0.113.7"))).thrown).toBeUndefined();
  });

  it("does not spend a page token on the view beacon (POST /visita)", async () => {
    const limit = await loadLimit();
    for (let i = 0; i < 40; i++)
      await limit.limitPages(page("203.0.113.7", { method: "POST" }, "/visita"), async () => new Response(null, { status: 204 }));
    for (let i = 0; i < 30; i++) expect((await visit(limit, page("203.0.113.7"))).thrown).toBeUndefined();
  });

  it("does not limit a request without the IP header (development)", async () => {
    const limit = await loadLimit();
    for (let i = 0; i < 50; i++) expect((await visit(limit, page())).thrown).toBeUndefined();
  });

  it("shares one bucket across an IPv6 /64 and keeps other visitors apart", async () => {
    const limit = await loadLimit();
    for (let i = 0; i < 30; i++) await visit(limit, page(`2001:db8:1:2::${i + 1}`));
    expect((await visit(limit, page("2001:db8:1:2:ffff::9"))).thrown).toBeDefined();
    expect((await visit(limit, page("2001:db8:1:3::1"))).thrown).toBeUndefined();
    expect((await visit(limit, page("203.0.113.7"))).thrown).toBeUndefined();
  });

  it("falls back to the defaults when the variables are invalid, instead of rejecting every page", async () => {
    const limit = await loadLimit({ NEXO_CABECALHO_IP: "X-Real-IP", NEXO_LIMITE_PAGINAS_POR_MINUTO: "abc", NEXO_LIMITE_PAGINAS_RAJADA: "0" });
    for (let i = 0; i < 30; i++) expect((await visit(limit, page("203.0.113.7"))).thrown).toBeUndefined();
    const { reply } = await visit(limit, page("203.0.113.7"));
    expect(reply.headers.get("Retry-After")).toBe("1");
  });
});
