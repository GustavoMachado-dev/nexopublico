import { describe, expect, it } from "vitest";
import { apendice, cabecalho, montarDados, type Recorte } from "./contexto";
import { custo, modelo } from "./modelos";
import { lerChave, montarChave } from "./recortes";
import { SISTEMA_RELATORIO } from "./sistema";

const recorte: Recorte = {
  chave: "deputado:1",
  rotulo: "Fulano",
  fonte: '/api/deputados/1?x="a"',
  carga: "2026-10-21",
  arquivos: [{ recurso: "deputados", ano: null, sha256: "abc" }, { recurso: "votacoes", ano: 2026, sha256: null }],
  dados: { nome: "Fulano", gasto: 10 },
};

describe("montarDados", () => {
  it("um bloco por recorte, com fonte escapada, carga e hashes", () => {
    const t = montarDados([recorte]);
    expect(t).toBe('<dados fonte="/api/deputados/1?x=&quot;a&quot;" carga="2026-10-21" sha256="abc">\n{"nome":"Fulano","gasto":10}\n</dados>');
  });
});

describe("identificação", () => {
  it("cabeçalho com modelo, esforço e data", () => {
    expect(cabecalho({ modelo: "claude-opus-5-5", esforco: "medium", data: "2026-10-22T15:00:00Z" })).toContain("`claude-opus-5-5`, esforço `medium`) em 22/10/2026");
  });
  it("apêndice com pedido, versão, dados e uso", () => {
    const a = apendice({
      pedido: "Resuma\n os dados",
      versaoSistema: "v1",
      recortes: [recorte],
      uso: { input_tokens: 1000, output_tokens: 500 },
      modeloId: "claude-opus-5-5",
      site: "https://site",
    });
    expect(a).toContain("**Pedido:** Resuma os dados");
    expect(a).toContain("versão v1");
    expect(a).toContain("https://site/api/deputados/1");
    expect(a).toContain("deputados: `abc`");
    expect(a).toContain("1.000 tokens de entrada");
  });
});

describe("custo", () => {
  it("Opus: entrada, saída e cache", () => {
    const c = custo(modelo("claude-opus-5-5"), { input_tokens: 1_000_000, output_tokens: 100_000, cache_read_input_tokens: 1_000_000, cache_creation_input_tokens: 0 });
    expect(c).toBeCloseTo(4 + 2 + 0.2);
  });
  it("Haiku muda de faixa acima de 100 mil tokens de entrada", () => {
    const m = modelo("claude-haiku-5-5");
    expect(custo(m, { input_tokens: 100_000, output_tokens: 0 })).toBeCloseTo(0.01);
    expect(custo(m, { input_tokens: 200_000, output_tokens: 0 })).toBeCloseTo(0.1);
  });
});

describe("chaves de recorte", () => {
  it("aceita as válidas e recusa o resto", () => {
    expect(lerChave("deputado:220593")).toEqual({ tipo: "deputado", alvo: "220593", ano: null });
    expect(lerChave("gastos::2025")).toEqual({ tipo: "gastos", alvo: "", ano: 2025 });
    expect(lerChave("comparacao:1,2,3:2024")?.alvo).toBe("1,2,3");
    expect(lerChave("comparacao:1")).toBeNull();
    expect(lerChave("votacao:2422905-68")?.alvo).toBe("2422905-68");
    expect(lerChave("votacao:../x")).toBeNull();
    expect(lerChave("outro:1")).toBeNull();
    expect(montarChave("gastos-deputado", "5", 2025)).toBe("gastos-deputado:5:2025");
  });
});

describe("prompt de sistema", () => {
  it("é estável (sem data) e traz o dicionário", () => {
    expect(SISTEMA_RELATORIO).not.toMatch(/\d{2}\/\d{2}\/\d{4}/);
    expect(SISTEMA_RELATORIO).toContain("Presença em votações");
  });
});
