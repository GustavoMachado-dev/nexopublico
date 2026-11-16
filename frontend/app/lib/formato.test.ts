import { describe, expect, it } from "vitest";
import { compactCurrency } from "./formato";

const bare = (s: string) => s.replace(/\u00a0/g, " ");

describe("moedaCompacta", () => {
  it("uma casa decimal sempre em mil, mi e bi", () => {
    expect(bare(compactCurrency(486000))).toBe("R$ 486,0 mil");
    expect(bare(compactCurrency(454540))).toBe("R$ 454,5 mil");
    expect(bare(compactCurrency(241_020_951))).toBe("R$ 241,0 mi");
    expect(bare(compactCurrency(2_300_000_000))).toBe("R$ 2,3 bi");
  });

  it("abaixo de mil, inteiro", () => {
    expect(bare(compactCurrency(850.4))).toBe("R$ 850");
    expect(bare(compactCurrency(0))).toBe("R$ 0");
  });

  it("ausente", () => {
    expect(compactCurrency(null)).toBe("—");
  });
});
