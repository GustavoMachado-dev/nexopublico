import { describe, expect, it } from "vitest";
import { rootSource, TEXT_SIZE_SCRIPT } from "~/lib/display";

describe("rootSource", () => {
  it("scale relative to the browser's size", () => {
    expect(rootSource("pequeno")).toBe("87.5%");
    expect(rootSource("xgrande")).toBe("125%");
  });

  it("default, missing or unknown keep the browser's size", () => {
    expect(rootSource("padrao")).toBe("");
    expect(rootSource(null)).toBe("");
    expect(rootSource("enorme")).toBe("");
  });

  it("the pre-paint script is valid JavaScript", () => {
    expect(() => new Function(TEXT_SIZE_SCRIPT)).not.toThrow();
  });
});
