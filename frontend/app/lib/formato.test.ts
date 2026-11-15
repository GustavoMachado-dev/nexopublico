import { describe, expect, it } from "vitest";
import { moedaCompacta } from "./formato";

const sem = (s: string) => s.replace(/\u00a0/g, " ");

describe("moedaCompacta", () => {
  it("uma casa decimal sempre em mil, mi e bi", () => {
    expect(sem(moedaCompacta(486000))).toBe("R$ 486,0 mil");
    expect(sem(moedaCompacta(454540))).toBe("R$ 454,5 mil");
    expect(sem(moedaCompacta(241_020_951))).toBe("R$ 241,0 mi");
    expect(sem(moedaCompacta(2_300_000_000))).toBe("R$ 2,3 bi");
  });

  it("abaixo de mil, inteiro", () => {
    expect(sem(moedaCompacta(850.4))).toBe("R$ 850");
    expect(sem(moedaCompacta(0))).toBe("R$ 0");
  });

  it("ausente", () => {
    expect(moedaCompacta(null)).toBe("—");
  });
});
