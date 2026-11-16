import { describe, expect, it } from "vitest";
import { w3cDate, escapeXml } from "./xml";

describe("xml", () => {
  it("escapa os cinco caracteres reservados", () => {
    expect(escapeXml(`a&b<c>d"e'f`)).toBe("a&amp;b&lt;c&gt;d&quot;e&apos;f");
  });
  it("data W3C em UTC", () => {
    expect(w3cDate("2026-10-19T17:05:01.83018Z")).toBe("2026-10-19");
  });
});
