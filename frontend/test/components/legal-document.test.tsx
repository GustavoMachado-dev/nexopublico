import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { LegalDocument } from "~/components/legal-document";

const html = () =>
  renderToStaticMarkup(
    <LegalDocument
      title="Termos"
      version="2026-01-01"
      preamble="Preâmbulo"
      clauses={[{ id: "a", title: "Primeira", items: ["Item numerado", { block: <table data-bloco="sim" /> }, "Outro item"] }]}
    />,
  );

describe("LegalDocument", () => {
  it("renders a { block } item unnumbered and numbers only the text items", () => {
    const h = html();
    expect(h).toContain('data-bloco="sim"');
    expect(h).toContain("1.1.");
    expect(h).toContain("1.2.");
    expect(h).not.toContain("1.3.");
  });
});
