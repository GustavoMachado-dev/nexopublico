import { afterEach, describe, expect, it, vi } from "vitest";
import { generate, listModels } from "./provedor";

/** Resposta em SSE, como a API compatível com a da OpenAI envia, partida em pedaços arbitrários. */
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

const input = { provedor: "qwen" as const, chave: "sk-teste", modelo: "qwen-plus", esforco: "medium" as const, maxTokens: 100, dados: "<dados/>", pedido: "Resuma" };

afterEach(() => vi.unstubAllGlobals());

describe("API compatível com a da OpenAI", () => {
  it("junta o texto do fluxo, lê o uso e o motivo de parada", async () => {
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

    expect(r.texto).toBe("Olá, mundo.");
    expect(partials.at(-1)).toBe("Olá, mundo.");
    expect(r.modelo).toBe("qwen-plus-2026");
    expect(r.parada).toBe("limite");
    expect(r.uso).toMatchObject({ input_tokens: 100, cache_read_input_tokens: 20, output_tokens: 30 });

    const [url, init] = call.mock.calls[0];
    expect(url).toBe("https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions");
    expect((init?.headers as Record<string, string>).Authorization).toBe("Bearer sk-teste");
    const body = JSON.parse(String(init?.body));
    expect(body).toMatchObject({ model: "qwen-plus", stream: true, max_tokens: 100, stream_options: { include_usage: true } });
    expect(body.messages[0].role).toBe("system");
    expect(body.messages[1].content).toContain("Pedido:\nResuma");
  });

  it("OpenAI recebe max_completion_tokens", async () => {
    const call = vi.fn(async (_url: string, _init?: RequestInit) => flow(["[DONE]"]));
    vi.stubGlobal("fetch", call);
    await generate({ ...input, provedor: "openai" }, () => {}, new AbortController().signal);
    const body = JSON.parse(String(call.mock.calls[0][1]?.body));
    expect(body.max_completion_tokens).toBe(100);
    expect(body.max_tokens).toBeUndefined();
  });

  it("traduz os erros HTTP sem expor a chave", async () => {
    vi.stubGlobal("fetch", async () => new Response(JSON.stringify({ error: { message: "bad key sk-teste" } }), { status: 401 }));
    await expect(generate(input, () => {}, new AbortController().signal)).rejects.toThrow("Chave de API inválida");
    vi.stubGlobal("fetch", async () => new Response(JSON.stringify({ error: { message: "model x does not exist" } }), { status: 404 }));
    await expect(generate(input, () => {}, new AbortController().signal)).rejects.toThrow("Modelo não encontrado");
    vi.stubGlobal("fetch", async () => {
      throw new TypeError("Failed to fetch");
    });
    await expect(generate(input, () => {}, new AbortController().signal)).rejects.toThrow("Sem conexão com a Alibaba Cloud");
  });

  it("lista os modelos da conta, sem o prefixo models/ do Gemini", async () => {
    vi.stubGlobal("fetch", async () => new Response(JSON.stringify({ data: [{ id: "models/gemini-b" }, { id: "models/gemini-a" }, { id: "models/gemini-a" }] })));
    expect(await listModels("gemini", "k")).toEqual(["gemini-a", "gemini-b"]);
  });
});
