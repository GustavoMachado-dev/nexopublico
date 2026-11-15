import { describe, expect, it } from "vitest";
import { fonteDaRaiz, SCRIPT_TAMANHO_TEXTO } from "./exibicao";

describe("fonteDaRaiz", () => {
  it("escala relativa ao tamanho do navegador", () => {
    expect(fonteDaRaiz("pequeno")).toBe("87.5%");
    expect(fonteDaRaiz("xgrande")).toBe("125%");
  });

  it("padrão, ausente ou desconhecido deixam o do navegador", () => {
    expect(fonteDaRaiz("padrao")).toBe("");
    expect(fonteDaRaiz(null)).toBe("");
    expect(fonteDaRaiz("enorme")).toBe("");
  });

  it("o script de antes da pintura é JavaScript válido", () => {
    expect(() => new Function(SCRIPT_TAMANHO_TEXTO)).not.toThrow();
  });
});
