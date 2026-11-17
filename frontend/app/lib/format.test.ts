import { describe, expect, it } from "vitest";
import { compactCurrency } from "./format";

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
