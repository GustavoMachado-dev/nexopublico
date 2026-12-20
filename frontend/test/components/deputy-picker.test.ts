import { describe, expect, it } from "vitest";
import { deputyCount } from "~/components/deputy-picker";

describe("deputyCount", () => {
  it("announces none, one and many results", () => {
    expect(deputyCount(0)).toBe("Nenhum deputado encontrado.");
    expect(deputyCount(1)).toBe("1 deputado encontrado");
    expect(deputyCount(8)).toBe("8 deputados encontrados");
  });
});
