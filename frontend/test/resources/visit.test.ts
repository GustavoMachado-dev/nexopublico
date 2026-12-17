import { afterEach, describe, expect, it, vi } from "vitest";

const notify = vi.fn();

vi.mock("~/infra/container.server", () => {
  const silent = { debug() {}, info() {}, warn() {}, error() {}, child: (): unknown => silent };
  return { logger: silent, backend: { internal: { notify } } };
});

/** resources/visit read again from the environment, with the /interno credential and NEXO_CACHE_BORDA as given. */
async function loadVisit(edgeSeconds?: string) {
  vi.resetModules();
  vi.stubEnv("NEXO_INTERNO_SENHA", "segredo");
  vi.stubEnv("NEXO_CABECALHO_IP", "X-Real-IP");
  vi.stubEnv("NEXO_SITE_URL", "https://nexo.exemplo.dev");
  if (edgeSeconds !== undefined) vi.stubEnv("NEXO_CACHE_BORDA", edgeSeconds);
  return import("~/resources/visit");
}

const beacon = (body: string) =>
  new Request("http://localhost/visita", {
    method: "POST",
    body,
    headers: { "X-Real-IP": "203.0.113.7", "User-Agent": "Firefox/140.0", Origin: "https://nexo.exemplo.dev" },
  });

/** The action's arguments: only the request matters to it. */
const args = (request: Request) => ({ request, params: {}, context: {} }) as never;

afterEach(() => {
  vi.unstubAllEnvs();
  notify.mockReset();
});

describe("POST /visita", () => {
  it("counts the view with the visitor's IP and User-Agent and keeps only an external referrer", async () => {
    const { action } = await loadVisit("3600");
    const reply = await action(args(beacon(JSON.stringify({ pagina: "/deputados/204554", referer: "https://g1.globo.com/politica/" }))));
    expect(reply.status).toBe(204);
    expect(reply.headers.get("Cache-Control")).toBe("no-store");
    expect(notify).toHaveBeenCalledWith("/interno/visitas", {
      ip: "203.0.113.7",
      userAgent: "Firefox/140.0",
      referer: "https://g1.globo.com/politica/",
      tipo: "pagina",
    });

    await action(args(beacon(JSON.stringify({ pagina: "/incorporar/gastos", referer: "https://nexo.exemplo.dev/gastos" }))));
    expect(notify).toHaveBeenLastCalledWith("/interno/visitas", expect.objectContaining({ referer: undefined, tipo: "incorporado" }));
  });

  it("refuses beacons from other sites or without an origin", async () => {
    const { action } = await loadVisit("3600");
    const body = JSON.stringify({ pagina: "/deputados" });
    const foreign = new Request("http://localhost/visita", {
      method: "POST",
      body,
      headers: { "X-Real-IP": "203.0.113.8", Origin: "https://outro.exemplo" },
    });
    const anonymous = new Request("http://localhost/visita", { method: "POST", body, headers: { "X-Real-IP": "203.0.113.8" } });
    expect((await action(args(foreign))).status).toBe(403);
    expect((await action(args(anonymous))).status).toBe(403);
    expect(notify).not.toHaveBeenCalled();
  });

  it("limits each visitor to the page allowance", async () => {
    const { action } = await loadVisit("3600");
    const send = () =>
      new Request("http://localhost/visita", {
        method: "POST",
        body: JSON.stringify({ pagina: "/deputados" }),
        headers: { "X-Real-IP": "198.51.100.9", Origin: "https://nexo.exemplo.dev" },
      });
    const statuses: number[] = [];
    for (let i = 0; i < 35; i++) statuses.push((await action(args(send()))).status);
    expect(statuses.filter((s) => s === 204)).toHaveLength(30);
    expect(statuses.at(-1)).toBe(429);
  });

  it("answers 405 to GET", async () => {
    const { loader } = await loadVisit("3600");
    const reply = loader();
    expect(reply.status).toBe(405);
    expect(reply.headers.get("Allow")).toBe("POST");
  });

  it("rejects a body that is not what the beacon sends", async () => {
    const { action } = await loadVisit("3600");
    for (const body of ["não é json", JSON.stringify({ pagina: "deputados" }), JSON.stringify({ pagina: 3 })]) {
      expect((await action(args(beacon(body)))).status).toBe(400);
    }
    expect(notify).not.toHaveBeenCalled();
  });

  it("refuses a body larger than the beacon sends (413), without counting it", async () => {
    const { action } = await loadVisit("3600");
    const reply = await action(args(beacon(JSON.stringify({ pagina: "/" + "a".repeat(5000) }))));
    expect(reply.status).toBe(413);
    expect(notify).not.toHaveBeenCalled();
  });

  it("answers 404 without the edge cache: the server counts the pages it serves", async () => {
    const { action } = await loadVisit();
    expect((await action(args(beacon(JSON.stringify({ pagina: "/" }))))).status).toBe(404);
    expect(notify).not.toHaveBeenCalled();
  });
});
