import { describe, expect, it } from "vitest";
import { compactCurrency, deputyName, deputyTitle } from "./format";

const bare = (s: string) => s.replace(/\u00a0/g, " ");

describe("compactCurrency", () => {
  it("always one decimal place in mil, mi and bi", () => {
    expect(bare(compactCurrency(486000))).toBe("R$ 486,0 mil");
    expect(bare(compactCurrency(454540))).toBe("R$ 454,5 mil");
    expect(bare(compactCurrency(241_020_951))).toBe("R$ 241,0 mi");
    expect(bare(compactCurrency(2_300_000_000))).toBe("R$ 2,3 bi");
  });

  it("below a thousand, a whole number", () => {
    expect(bare(compactCurrency(850.4))).toBe("R$ 850");
    expect(bare(compactCurrency(0))).toBe("R$ 0");
  });

  it("missing", () => {
    expect(compactCurrency(null)).toBe("—");
  });
});

describe("deputyTitle", () => {
  it("follows the sex the Chamber publishes", () => {
    expect(deputyTitle("F")).toBe("Deputada");
    expect(deputyTitle("M")).toBe("Deputado");
  });

  it("neutral when the sex is unknown: never a guessed gender", () => {
    expect(deputyTitle(null)).toBe("Parlamentar");
    expect(deputyTitle(undefined)).toBe("Parlamentar");
    expect(deputyTitle("")).toBe("Parlamentar");
  });
});

describe("deputyName", () => {
  it("neutral fallback without the name", () => {
    expect(deputyName({ id: 7, nome: null })).toBe("Parlamentar 7");
    expect(deputyName({ id: 7, nome: "Ana" })).toBe("Ana");
  });
});
