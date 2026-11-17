import { renderToStaticMarkup } from "react-dom/server";
import { createMemoryRouter, RouterProvider } from "react-router";
import { describe, expect, it } from "vitest";
import { ReportText } from "./report";

const html = (md: string) => {
  const router = createMemoryRouter([{ path: "/", element: <ReportText markdown={md} /> }]);
  return renderToStaticMarkup(<RouterProvider router={router} />);
};

describe("ReportText", () => {
  it("does not render raw HTML", () => {
    const h = html('Texto <script>alert(1)</script> <b onclick="x()">negrito</b>');
    expect(h).not.toContain("<script");
    expect(h).not.toContain("onclick");
  });
  it("drops non-http(s) links and opens the others in a new tab", () => {
    const h = html("[a](javascript:alert(1)) [b](https://www.camara.leg.br/x)");
    expect(h).not.toContain("javascript:");
    expect(h).toContain('href="https://www.camara.leg.br/x" target="_blank" rel="noopener noreferrer nofollow"');
  });
  it("does not load images", () => {
    const h = html("![rastreio](https://externo.example/p.gif)");
    expect(h).not.toContain("<img");
    expect(h).not.toContain("externo.example");
  });
  it("Markdown tables become tables", () => {
    expect(html("| a | b |\n|---|---|\n| 1 | 2 |")).toContain("<table");
  });
});
