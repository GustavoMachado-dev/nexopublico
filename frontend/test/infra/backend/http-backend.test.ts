import { describe, expect, it, vi } from "vitest";
import type { Caller } from "~/core/ports/backend";
import type { Logger } from "~/core/ports/logger";
import { HttpBackend, queryString, type HttpBackendOptions } from "~/infra/backend/http-backend.server";

const silent: Logger = { debug() {}, info() {}, warn() {}, error() {}, child: () => silent };

const caller = (ip = "203.0.113.7"): Caller => ({ signal: new AbortController().signal, headers: new Headers({ "X-Real-IP": ip }) });

/** A fetch whose replies the test releases one by one, to hold calls in flight. */
function controlledFetch() {
  const pending: { url: string; init: RequestInit; reply: (r: Response) => void }[] = [];
  const fetch = vi.fn(
    (url: string | URL | Request, init?: RequestInit) =>
      new Promise<Response>((reply) => pending.push({ url: String(url), init: init ?? {}, reply })),
  ) as unknown as typeof globalThis.fetch;
  return { fetch, pending };
}

const json = (body: unknown, status = 200, headers: Record<string, string> = {}) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json", ...headers } });

function backend(options: Partial<HttpBackendOptions> = {}) {
  return new HttpBackend({
    baseUrl: "http://api",
    timeoutMs: 1000,
    concurrency: 1,
    waitMs: 50,
    internal: { user: "frontend", password: "segredo" },
    admin: null,
    logger: silent,
    visitorIp: (c) => c.headers.get("X-Real-IP") ?? "",
    requestId: () => "req-12345678",
    ...options,
  });
}

const flush = () => new Promise((resolve) => setTimeout(resolve, 0));

describe("HttpBackend", () => {
  it("sends the visitor's IP, the internal credential and the request id", async () => {
    const { fetch, pending } = controlledFetch();
    const call = backend({ fetch }).get<{ ok: boolean }>(caller(), "/api/partidos", { legislatura: 57, vazio: "" });
    await flush();
    const headers = pending[0].init.headers as Record<string, string>;
    expect(pending[0].url).toBe("http://api/api/partidos?legislatura=57");
    expect(headers).toMatchObject({ "X-Nexo-Interno": "segredo", "X-Nexo-Visitante": "203.0.113.7", "X-Request-Id": "req-12345678" });
    pending[0].reply(json({ ok: true }));
    await expect(call).resolves.toEqual({ ok: true });
  });

  it("keeps the calls of signed-in people out of the bulkhead of sign-in, sign-up and recovery", async () => {
    const { fetch, pending } = controlledFetch();
    const gateway = backend({ fetch, waitMs: 20 });
    for (let i = 0; i < 8; i++) void gateway.internal.post("/interno/conta/cadastro", { email: `p${i}@exemplo.com` });
    const ninth = gateway.internal.post("/interno/conta/entrada", { email: "x@exemplo.com" });
    const session = gateway.internal.post("/interno/conta/sessao", { sessao: "a".repeat(43) });
    await flush();
    // the session call reaches the backend while the ninth anonymous one waits for a slot
    expect(pending).toHaveLength(9);
    expect(pending[8].url).toBe("http://api/interno/conta/sessao");
    await expect(ninth).rejects.toMatchObject({ init: { status: 503 } });
    pending[8].reply(json({ id: 1 }));
    await expect(session).resolves.toMatchObject({ status: 200 });
  });

  it("holds visitors' calls to the bulkhead's capacity and answers 503 when no slot frees in time", async () => {
    const { fetch, pending } = controlledFetch();
    const gateway = backend({ fetch, concurrency: 1, waitMs: 20 });
    const first = gateway.get(caller(), "/api/a");
    const second = gateway.get(caller(), "/api/b");
    await flush();
    // the second call waits for the slot instead of reaching the backend
    expect(pending).toHaveLength(1);
    await expect(second).rejects.toMatchObject({ init: { status: 503 } });
    pending[0].reply(json({}));
    await first;
  });

  it("stops waiting for a slot as soon as the visitor leaves", async () => {
    const { fetch } = controlledFetch();
    const gateway = backend({ fetch, waitMs: 10_000 });
    void gateway.get(caller(), "/api/a").catch(() => {});
    const controller = new AbortController();
    const leaving = gateway.get({ ...caller(), signal: controller.signal }, "/api/b");
    controller.abort(new DOMException("left", "AbortError"));
    await expect(leaving).rejects.toMatchObject({ name: "AbortError" });
  });

  it("turns concurrent shared calls into one backend call (single flight)", async () => {
    const { fetch, pending } = controlledFetch();
    const gateway = backend({ fetch, concurrency: 8 });
    const calls = [1, 2, 3].map(() => gateway.getShared<number[]>("/api/referencias", 600, { legislatura: 57 }));
    await flush();
    expect(pending).toHaveLength(1);
    expect((pending[0].init.headers as Record<string, string>)["X-Nexo-Visitante"]).toBeUndefined();
    pending[0].reply(json([1]));
    expect(await Promise.all(calls)).toEqual([[1], [1], [1]]);
  });

  it("queues notifications while their 4 slots are taken and sends them as slots free", async () => {
    const { fetch, pending } = controlledFetch();
    const warn = vi.fn();
    const gateway = backend({ fetch, logger: { ...silent, warn } });
    for (let i = 0; i < 6; i++) gateway.internal.notify("/interno/visitas", { i });
    await flush();
    // Only 4 reach the backend at once; the other 2 wait instead of being lost.
    expect(pending).toHaveLength(4);
    expect(warn).not.toHaveBeenCalled();
    pending[0].reply(new Response(null, { status: 204 }));
    await flush();
    expect(pending).toHaveLength(5);
    expect((pending[0].init.headers as Record<string, string>).Authorization).toBe(`Basic ${Buffer.from("frontend:segredo").toString("base64")}`);
  });

  it("drops a notification only when its queue is full (real overload)", async () => {
    const { fetch, pending } = controlledFetch();
    const warn = vi.fn();
    const gateway = backend({ fetch, logger: { ...silent, warn } });
    // 4 in flight + 64 waiting fill the bulkhead; the 69th is dropped.
    for (let i = 0; i < 69; i++) gateway.internal.notify("/interno/visitas", { i });
    await flush();
    expect(pending).toHaveLength(4);
    expect(warn).toHaveBeenCalledWith("backend.notify_dropped", expect.objectContaining({ dropped: 1 }));
  });

  it("sends nothing to /interno without the credential", async () => {
    const { fetch, pending } = controlledFetch();
    backend({ fetch, internal: null }).internal.notify("/interno/acessos", {});
    await flush();
    expect(pending).toHaveLength(0);
  });

  it("returns the 202 of a resource being fetched from the Chamber as a result", async () => {
    const { fetch, pending } = controlledFetch();
    const call = backend({ fetch }).getOrAwait(caller(), "/api/proposicoes/1");
    await flush();
    pending[0].reply(json({ detail: "Buscando na Câmara" }, 202, { "Retry-After": "15" }));
    await expect(call).resolves.toEqual({ loading: true, retryInSeconds: 15, message: "Buscando na Câmara" });
  });

  it("turns an error status into a route error with Problem Details and Retry-After", async () => {
    const { fetch, pending } = controlledFetch();
    const call = backend({ fetch }).get(caller(), "/api/x");
    await flush();
    pending[0].reply(json({ title: "Muitas requisições" }, 429, { "Retry-After": "30" }));
    await expect(call).rejects.toMatchObject({ data: { title: "Muitas requisições", status: 429, retryAfter: 30 }, init: { status: 429 } });
  });
});

describe("queryString", () => {
  it("leaves out empty values and repeats array keys", () => {
    expect(queryString({ tipo: ["PL", "PEC"], ano: 2026, q: "", x: null, y: undefined })).toBe("tipo=PL&tipo=PEC&ano=2026");
    expect(queryString(new URLSearchParams("a=1&a=2"))).toBe("a=1&a=2");
  });
});
