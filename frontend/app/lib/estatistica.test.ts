import { describe, expect, it } from "vitest";
import { densidade, fracaoAbaixo, larguraSilverman, quantil } from "./estatistica";

describe("quantil", () => {
  it("interpola entre os vizinhos (tipo 7)", () => {
    const v = [1, 2, 3, 4];
    expect(quantil(v, 0)).toBe(1);
    expect(quantil(v, 0.5)).toBe(2.5);
    expect(quantil(v, 0.25)).toBe(1.75);
    expect(quantil(v, 1)).toBe(4);
  });
});

describe("fracaoAbaixo", () => {
  it("conta só os estritamente menores", () => {
    expect(fracaoAbaixo([1, 2, 2, 3], 2)).toBe(0.25);
    expect(fracaoAbaixo([1, 2, 3], 10)).toBe(1);
  });
});

describe("densidade", () => {
  const amostra = Array.from({ length: 200 }, (_, i) => 100 + (i % 20) * 5).sort((a, b) => a - b);

  it("integra aproximadamente 1 no intervalo (bordas refletidas)", () => {
    const d = densidade(amostra, 100, 195, 400);
    const passo = (195 - 100) / 399;
    const area = d.reduce((s, p) => s + p.y * passo, 0);
    expect(area).toBeGreaterThan(0.97);
    expect(area).toBeLessThan(1.03);
  });

  it("largura de banda positiva e menor que a amplitude", () => {
    const h = larguraSilverman(amostra);
    expect(h).toBeGreaterThan(0);
    expect(h).toBeLessThan(95);
  });
});
