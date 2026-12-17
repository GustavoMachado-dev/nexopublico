import { describe, expect, it } from "vitest";
import { w3cDate, escapeXml } from "~/lib/xml";

describe("xml", () => {
  it("escapes the five reserved characters", () => {
    expect(escapeXml(`a&b<c>d"e'f`)).toBe("a&amp;b&lt;c&gt;d&quot;e&apos;f");
  });
  it("W3C date in UTC", () => {
    expect(w3cDate("2026-10-19T17:05:01.83018Z")).toBe("2026-10-19");
  });
});
