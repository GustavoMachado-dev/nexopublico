import { describe, expect, it, vi } from "vitest";
import { cacheAtEdge } from "~/lib/edge-cache.server";
import { loader } from "~/resources/image";

vi.mock("~/server/sharing.server", () => ({
  itemPreview: async (_kind: string, id: string) => (id === "204554" ? { preview: {}, parameters: { legislatura: 57 } } : null),
}));
vi.mock("~/server/references.server", () => ({
  dataStatus: async () => ({ cargas: [{ recurso: "deputados", ano: null, concluidaEm: "2026-12-16T18:00:00Z" }] }),
}));
vi.mock("~/lib/image.server", () => ({ ServerBusy: class extends Error {}, pngImage: async () => new Uint8Array([137, 80, 78, 71]) }));
vi.mock("~/lib/accesses.server", () => ({ recordAccess() {} }));

/** The loader's arguments: the request and the route parameters. */
const args = (headers: HeadersInit = {}, file = "204554.png") =>
  ({
    request: new Request(`http://localhost/imagens/deputados/${file}`, { headers }),
    params: { tipo: "deputados", arquivo: file },
  }) as never;

/** The image route behind the root middleware that sets the cache policy. */
const serve = (headers?: HeadersInit) => cacheAtEdge(new Request("http://localhost/imagens/deputados/204554.png"), () => loader(args(headers)));

describe("GET /imagens/:tipo/:arquivo", () => {
  it("revalidates with a 304 that keeps the 200's Cache-Control and ETag, so the cached image is not dropped", async () => {
    const first = await serve();
    expect(first.status).toBe(200);
    const etag = first.headers.get("ETag");
    expect(etag).toMatch(/^W\/"/);

    const again = await serve({ "If-None-Match": etag! });
    expect(again.status).toBe(304);
    expect(again.headers.get("ETag")).toBe(etag);
    expect(again.headers.get("Cache-Control")).toBe(first.headers.get("Cache-Control"));
    expect(again.headers.get("Cache-Control")).toBe("public, max-age=3600, s-maxage=86400");
  });

  it("reads the item from a name with the layout version, as from the older name without it", async () => {
    const versioned = await loader(args({}, "204554-v2.png"));
    expect(versioned.status).toBe(200);
    expect(versioned.headers.get("ETag")).toBe((await loader(args())).headers.get("ETag"));
  });

  it("answers 200 with the image when the ETag is outdated", async () => {
    const reply = await serve({ "If-None-Match": 'W/"antiga"' });
    expect(reply.status).toBe(200);
    expect(reply.headers.get("Content-Type")).toBe("image/png");
  });
});
