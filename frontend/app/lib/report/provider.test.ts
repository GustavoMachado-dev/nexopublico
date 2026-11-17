import { afterEach, describe, expect, it, vi } from "vitest";
import { generate, listModels } from "./provider";

/** SSE response, as the OpenAI-compatible API sends it, split into arbitrary chunks. */
function flow(excerpts: unknown[], split = 7): Response {
  const text = excerpts.map((t) => `data: ${typeof t === "string" ? t : JSON.stringify(t)}\n\n`).join("");
  const chunks = text.match(new RegExp(`[\\s\\S]{1,${split}}`, "g")) ?? [];
  const body = new ReadableStream<Uint8Array>({
    start(c) {
      chunks.forEach((p) => c.enqueue(new TextEncoder().encode(p)));
      c.close();
    },
  });
  return new Response(body, { status: 200, headers: { "Content-Type": "text/event-stream" } });
}

const input = { provider: "qwen" as const, apiKey: "sk-teste", model: "qwen-plus", effort: "medium" as const, maxTokens: 100, data: "<dados/>", request: "Resuma" };

afterEach(() => vi.unstubAllGlobals());

describe("OpenAI-compatible API", () => {
  it("joins the streamed text, reads the usage and the stop reason", async () => {
    const call = vi.fn(async (_url: string, _init?: RequestInit) =>
      flow([
        { model: "qwen-plus-2026", choices: [{ delta: { content: "Olá, " } }] },
        { choices: [{ delta: { content: "mundo." }, finish_reason: "length" }] },
        { choices: [], usage: { prompt_tokens: 120, completion_tokens: 30, prompt_tokens_details: { cached_tokens: 20 } } },
        "[DONE]",
      ]),
    );
    vi.stubGlobal("fetch", call);
    const partials: string[] = [];
    const r = await generate(input, (t) => partials.push(t), new AbortController().signal);

    expect(r.text).toBe("Olá, mundo.");
    expect(partials.at(-1)).toBe("Olá, mundo.");
    expect(r.model).toBe("qwen-plus-2026");
    expect(r.stalled).toBe("limite");
    expect(r.usage).toMatchObject({ input_tokens: 100, cache_read_input_tokens: 20, output_tokens: 30 });

    const [url, init] = call.mock.calls[0];
    expect(url).toBe("https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions");
    expect((init?.headers as Record<string, string>).Authorization).toBe("Bearer sk-teste");
    const body = JSON.parse(String(init?.body));
    expect(body).toMatchObject({ model: "qwen-plus", stream: true, max_tokens: 100, stream_options: { include_usage: true } });
    expect(body.messages[0].role).toBe("system");
    expect(body.messages[1].content).toContain("Pedido:\nResuma");
  });

  it("OpenAI receives max_completion_tokens", async () => {
    const call = vi.fn(async (_url: string, _init?: RequestInit) => flow(["[DONE]"]));
    vi.stubGlobal("fetch", call);
    await generate({ ...input, provider: "openai" }, () => {}, new AbortController().signal);
    const body = JSON.parse(String(call.mock.calls[0][1]?.body));
    expect(body.max_completion_tokens).toBe(100);
    expect(body.max_tokens).toBeUndefined();
  });

  it("translates HTTP errors without exposing the key", async () => {
    vi.stubGlobal("fetch", async () => new Response(JSON.stringify({ error: { message: "bad key sk-teste" } }), { status: 401 }));
    await expect(generate(input, () => {}, new AbortController().signal)).rejects.toThrow("Chave de API inválida");
    vi.stubGlobal("fetch", async () => new Response(JSON.stringify({ error: { message: "model x does not exist" } }), { status: 404 }));
    await expect(generate(input, () => {}, new AbortController().signal)).rejects.toThrow("Modelo não encontrado");
    vi.stubGlobal("fetch", async () => {
      throw new TypeError("Failed to fetch");
    });
    await expect(generate(input, () => {}, new AbortController().signal)).rejects.toThrow("Sem conexão com a Alibaba Cloud");
  });

  it("lists the account's models, without Gemini's models/ prefix", async () => {
    vi.stubGlobal("fetch", async () => new Response(JSON.stringify({ data: [{ id: "models/gemini-b" }, { id: "models/gemini-a" }, { id: "models/gemini-a" }] })));
    expect(await listModels("gemini", "k")).toEqual(["gemini-a", "gemini-b"]);
  });
});
