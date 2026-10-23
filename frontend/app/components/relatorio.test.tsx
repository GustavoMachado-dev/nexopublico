import { renderToStaticMarkup } from "react-dom/server";
import { createMemoryRouter, RouterProvider } from "react-router";
import { describe, expect, it } from "vitest";
import { TextoRelatorio } from "./relatorio";

const html = (md: string) => {
  const router = createMemoryRouter([{ path: "/", element: <TextoRelatorio markdown={md} /> }]);
  return renderToStaticMarkup(<RouterProvider router={router} />);
};

describe("TextoRelatorio", () => {
  it("não renderiza HTML bruto", () => {
    const h = html('Texto <script>alert(1)</script> <b onclick="x()">negrito</b>');
    expect(h).not.toContain("<script");
    expect(h).not.toContain("onclick");
  });
  it("descarta links que não são http(s) e abre os outros em outra aba", () => {
    const h = html("[a](javascript:alert(1)) [b](https://www.camara.leg.br/x)");
    expect(h).not.toContain("javascript:");
    expect(h).toContain('href="https://www.camara.leg.br/x" target="_blank" rel="noopener noreferrer nofollow"');
  });
  it("não carrega imagens", () => {
    const h = html("![rastreio](https://externo.example/p.gif)");
    expect(h).not.toContain("<img");
    expect(h).not.toContain("externo.example");
  });
  it("tabelas do Markdown viram tabelas", () => {
    expect(html("| a | b |\n|---|---|\n| 1 | 2 |")).toContain("<table");
  });
});
