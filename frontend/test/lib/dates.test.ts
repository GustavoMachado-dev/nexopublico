import { describe, expect, it } from "vitest";
import { todayInBrasilia } from "~/lib/dates";

describe("todayInBrasilia", () => {
  it("is still the old year in Brasília when it is already the new one in UTC", () => {
    expect(todayInBrasilia(new Date("2027-01-01T02:59:59Z"))).toBe("2026-12-31");
    expect(todayInBrasilia(new Date("2027-01-01T03:00:00Z"))).toBe("2027-01-01");
  });
});
