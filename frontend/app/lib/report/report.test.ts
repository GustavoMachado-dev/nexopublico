import { describe, expect, it } from "vitest";
import { appendix, header, buildData, aiPackage, type DataSlice } from "./context";
import { cost, model } from "./models";
import { PROVIDER_HOSTS, registeredModel } from "./providers";
import { readKey, buildKey } from "./slices";
import { REPORT_SYSTEM } from "./system";

const slice: DataSlice = {
  chave: "deputado:1",
  rotulo: "Fulano",
  fonte: '/api/deputados/1?x="a"',
  carga: "2026-10-21",
  arquivos: [{ recurso: "deputados", ano: null, sha256: "abc" }, { recurso: "votacoes", ano: 2026, sha256: null }],
  dados: { nome: "Fulano", gasto: 10 },
};

describe("buildData", () => {
  it("one block per slice, with escaped source, data load and hashes", () => {
    const t = buildData([slice]);
    expect(t).toBe('<dados fonte="/api/deputados/1?x=&quot;a&quot;" carga="2026-10-21" sha256="abc">\n{"nome":"Fulano","gasto":10}\n</dados>');
  });
});

describe("aiPackage", () => {
  it("joins the instructions, the data and the request into a single text", () => {
    const t = aiPackage("Instruções do sistema.", [slice], "Resuma os gastos.");
    expect(t.startsWith("Instruções do sistema.")).toBe(true);
    expect(t).toContain("<dados fonte=");
    expect(t).toContain('{"nome":"Fulano","gasto":10}');
    expect(t.trimEnd().endsWith("Pedido:\nResuma os gastos.")).toBe(true);
  });
  it("without a request, leaves a reminder in its place", () => {
    expect(aiPackage("x", [slice], "   ")).toContain("(descreva aqui o relatório");
  });
});

describe("identification", () => {
  it("header with model, effort and date", () => {
    expect(header({ model: "claude-opus-5-5", effort: "medium", data: "2026-10-22T15:00:00Z" })).toContain("`claude-opus-5-5`, esforço `medium`) em 22/10/2026");
  });
  it("appendix with request, version, data and usage", () => {
    const a = appendix({
      request: "Resuma\n os dados",
      systemVersion: "v1",
      slices: [slice],
      usage: { input_tokens: 1000, output_tokens: 500 },
      modelId: "claude-opus-5-5",
      site: "https://site",
    });
    expect(a).toContain("**Pedido:** Resuma os dados");
    expect(a).toContain("versão v1");
    expect(a).toContain("https://site/api/deputados/1");
    expect(a).toContain("deputados: `abc`");
    expect(a).toContain("1.000 tokens de entrada");
  });
});

describe("cost", () => {
  it("Opus: input, output and cache", () => {
    const c = cost(model("claude-opus-5-5"), { input_tokens: 1_000_000, output_tokens: 100_000, cache_read_input_tokens: 1_000_000, cache_creation_input_tokens: 0 });
    expect(c).toBeCloseTo(4 + 2 + 0.2);
  });
  it("Haiku changes price tier above 100 thousand input tokens", () => {
    const m = model("claude-haiku-5-5");
    expect(cost(m, { input_tokens: 100_000, output_tokens: 0 })).toBeCloseTo(0.01);
    expect(cost(m, { input_tokens: 200_000, output_tokens: 0 })).toBeCloseTo(0.1);
  });
});

describe("slice keys", () => {
  it("accepts the valid ones and rejects the rest", () => {
    expect(readKey("deputado:220593")).toEqual({ kind: "deputado", target: "220593", year: null });
    expect(readKey("gastos::2025")).toEqual({ kind: "gastos", target: "", year: 2025 });
    expect(readKey("comparacao:1,2,3:2024")?.target).toBe("1,2,3");
    expect(readKey("comparacao:1")).toBeNull();
    expect(readKey("votacao:2422905-68")?.target).toBe("2422905-68");
    expect(readKey("votacao:../x")).toBeNull();
    expect(readKey("outro:1")).toBeNull();
    expect(buildKey("gastos-deputado", "5", 2025)).toBe("gastos-deputado:5:2025");
  });
});

describe("system prompt", () => {
  it("is stable (no date) and includes the dictionary", () => {
    expect(REPORT_SYSTEM).not.toMatch(/\d{2}\/\d{2}\/\d{4}/);
    expect(REPORT_SYSTEM).toContain("Presença em votações");
  });
});

describe("providers", () => {
  it("header and appendix of another provider: no effort and no made-up price", () => {
    expect(header({ model: "qwen-plus", effort: null, data: "2026-10-27T10:00:00Z", provider: "qwen" })).toContain("(`qwen-plus`, via Alibaba Cloud) em 27/10/2026");
    const a = appendix({ request: "x", systemVersion: "v1", slices: [], usage: { input_tokens: 10, output_tokens: 5 }, modelId: "qwen-plus", site: "s", provider: "qwen" });
    expect(a).toContain("custo conforme a tabela de preços da Alibaba Cloud");
    expect(a).not.toContain("US$");
  });
  it("without reported usage, the appendix does not show zero tokens", () => {
    const a = appendix({ request: "x", systemVersion: "v1", slices: [], usage: { input_tokens: 0, output_tokens: 0 }, modelId: "m", site: "s", provider: "mistral" });
    expect(a).not.toContain("**Uso:**");
  });
  it("registered model and CSP hosts", () => {
    expect(registeredModel("anthropic", "claude-opus-5-5")).toBe("claude-opus-5-5");
    expect(registeredModel("openrouter", "meta-llama/x")).toBe("openrouter:meta-llama/x");
    expect(PROVIDER_HOSTS).toContain("https://api.anthropic.com");
    expect(PROVIDER_HOSTS.every((h) => h.startsWith("https://"))).toBe(true);
  });
});
