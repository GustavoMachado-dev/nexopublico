import { afterEach, describe, expect, it, vi } from "vitest";
import { resetSingletons, singleton } from "~/core/singleton";

describe("singleton", () => {
  afterEach(resetSingletons);

  it("creates the instance once and returns the same one afterwards", () => {
    const create = vi.fn(() => ({ id: Math.random() }));
    expect(singleton("x", create)).toBe(singleton("x", create));
    expect(create).toHaveBeenCalledTimes(1);
  });

  it("keeps the instance when the module is evaluated again (HMR)", async () => {
    const first = singleton("y", () => ({}));
    vi.resetModules();
    const again = await import("~/core/singleton");
    expect(again.singleton("y", () => ({}))).toBe(first);
  });

  it("creates a new instance after a reset", () => {
    const first = singleton("z", () => ({}));
    resetSingletons();
    expect(singleton("z", () => ({}))).not.toBe(first);
  });
});
