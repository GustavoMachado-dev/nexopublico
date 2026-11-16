import { describe, expect, it } from "vitest";
import { kernelDensityEstimate, fractionBelow, silvermanBandwidth, quantile } from "./statistics";

describe("quantil", () => {
  it("interpola entre os vizinhos (tipo 7)", () => {
    const v = [1, 2, 3, 4];
    expect(quantile(v, 0)).toBe(1);
    expect(quantile(v, 0.5)).toBe(2.5);
    expect(quantile(v, 0.25)).toBe(1.75);
    expect(quantile(v, 1)).toBe(4);
  });
});

describe("fracaoAbaixo", () => {
  it("conta só os estritamente menores", () => {
    expect(fractionBelow([1, 2, 2, 3], 2)).toBe(0.25);
    expect(fractionBelow([1, 2, 3], 10)).toBe(1);
  });
});

describe("densidade", () => {
  const sample = Array.from({ length: 200 }, (_, i) => 100 + (i % 20) * 5).sort((a, b) => a - b);

  it("integra aproximadamente 1 no intervalo (bordas refletidas)", () => {
    const d = kernelDensityEstimate(sample, 100, 195, 400);
    const stride = (195 - 100) / 399;
    const area = d.reduce((s, p) => s + p.y * stride, 0);
    expect(area).toBeGreaterThan(0.97);
    expect(area).toBeLessThan(1.03);
  });

  it("largura de banda positiva e menor que a amplitude", () => {
    const h = silvermanBandwidth(sample);
    expect(h).toBeGreaterThan(0);
    expect(h).toBeLessThan(95);
  });
});
