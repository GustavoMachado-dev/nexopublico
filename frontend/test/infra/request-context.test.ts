import { describe, expect, it } from "vitest";
import { REQUEST_ID_HEADER, currentRequestId, withRequestContext } from "~/infra/request-context.server";

const serve = (headers: Record<string, string> = {}) => {
  let seen: string | undefined;
  const reply = withRequestContext(new Request("http://site/x", { headers }), async () => {
    // the context survives awaits
    await Promise.resolve();
    seen = currentRequestId();
    return new Response("ok");
  });
  return reply.then((r) => ({ seen, returned: r.headers.get(REQUEST_ID_HEADER) }));
};

describe("withRequestContext", () => {
  it("keeps the proxy's id, exposes it to the request's code and returns it", async () => {
    const { seen, returned } = await serve({ [REQUEST_ID_HEADER]: "caddy-0f3a9c2e" });
    expect(seen).toBe("caddy-0f3a9c2e");
    expect(returned).toBe("caddy-0f3a9c2e");
  });

  it("creates an id when the header is missing or malformed", async () => {
    const missing = await serve();
    const malformed = await serve({ [REQUEST_ID_HEADER]: "<script>" });
    expect(missing.seen).toMatch(/^[0-9a-f-]{36}$/);
    expect(malformed.seen).not.toBe("<script>");
    expect(malformed.returned).toBe(malformed.seen);
  });

  it("has no id outside a request", () => {
    expect(currentRequestId()).toBeUndefined();
  });
});
