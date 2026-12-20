import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import { RouteAnnouncer } from "~/components/route-announcer";

const html = (node: React.ReactNode) => renderToStaticMarkup(<MemoryRouter initialEntries={["/deputados"]}>{node}</MemoryRouter>);

describe("RouteAnnouncer", () => {
  it("is already in the server HTML as an empty polite live region", () => {
    expect(html(<RouteAnnouncer />)).toBe('<div class="sr-only" aria-live="polite" aria-atomic="true"></div>');
  });
});
