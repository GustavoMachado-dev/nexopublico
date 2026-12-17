import { describe, expect, it } from "vitest";
import { readLimited } from "~/infra/http/body.server";

/** A POST whose body arrives in the given chunks, without Content-Length. */
function streamed(...chunks: string[]) {
  const body = new ReadableStream<Uint8Array>({
    start(controller) {
      for (const chunk of chunks) controller.enqueue(new TextEncoder().encode(chunk));
      controller.close();
    },
  });
  return new Request("http://localhost/visita", { method: "POST", body, duplex: "half" } as RequestInit);
}

describe("readLimited", () => {
  it("returns the whole body up to the limit", async () => {
    const body = await readLimited(streamed("abc", "def"), 6);
    expect(new TextDecoder().decode(body!)).toBe("abcdef");
  });

  it("returns an empty body for a request without one", async () => {
    expect((await readLimited(new Request("http://localhost/"), 10))?.byteLength).toBe(0);
  });

  it("gives up past the limit, by Content-Length or by what was read", async () => {
    expect(await readLimited(streamed("abc", "defg"), 6)).toBeNull();
    const declared = new Request("http://localhost/visita", { method: "POST", body: "x", headers: { "Content-Length": "999" } });
    expect(await readLimited(declared, 6)).toBeNull();
  });
});
