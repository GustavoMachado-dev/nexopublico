import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import { HowWeCalculate } from "~/components/ui";

describe("HowWeCalculate", () => {
  it("is a link to the methodology in the server HTML, without the dialog", () => {
    const h = renderToStaticMarkup(
      <MemoryRouter>
        <HowWeCalculate metric="coesao" />
      </MemoryRouter>,
    );
    expect(h).toContain('href="/sobre#metodologia"');
    expect(h).not.toContain("<dialog");
  });
});
