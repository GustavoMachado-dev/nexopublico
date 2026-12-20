import { describe, expect, it } from "vitest";
import { deputyPageTitle } from "~/components/deputy";

describe("deputyPageTitle", () => {
  it("puts the tab in front of the deputy's name, except on the main tab", () => {
    expect(deputyPageTitle("Fulana de Tal", "PT-SP")).toBe("Fulana de Tal (PT-SP)");
    expect(deputyPageTitle("Fulana de Tal", "PT-SP", "Votações")).toBe("Votações — Fulana de Tal (PT-SP)");
  });

  it("leaves out the empty parentheses without party and state", () => {
    expect(deputyPageTitle("Fulana de Tal", "", "Trajetória")).toBe("Trajetória — Fulana de Tal");
  });
});
