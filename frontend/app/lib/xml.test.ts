import { describe, expect, it } from "vitest";
import { dataW3c, escaparXml } from "./xml";

describe("xml", () => {
  it("escapa os cinco caracteres reservados", () => {
    expect(escaparXml(`a&b<c>d"e'f`)).toBe("a&amp;b&lt;c&gt;d&quot;e&apos;f");
  });
  it("data W3C em UTC", () => {
    expect(dataW3c("2026-10-19T17:05:01.83018Z")).toBe("2026-10-19");
  });
});
