import { describe, expect, it } from "vitest";
import { rootSource, TEXT_SIZE_SCRIPT } from "./exibicao";

describe("fonteDaRaiz", () => {
  it("escala relativa ao tamanho do navegador", () => {
    expect(rootSource("pequeno")).toBe("87.5%");
    expect(rootSource("xgrande")).toBe("125%");
  });

  it("padrão, ausente ou desconhecido deixam o do navegador", () => {
    expect(rootSource("padrao")).toBe("");
    expect(rootSource(null)).toBe("");
    expect(rootSource("enorme")).toBe("");
  });

  it("o script de antes da pintura é JavaScript válido", () => {
    expect(() => new Function(TEXT_SIZE_SCRIPT)).not.toThrow();
  });
});
