import { describe, expect, it } from "vitest";
import { generateAtom, idTag, rfc3339Instant } from "./atom";

const FEED = {
  id: "feed/votacoes",
  titulo: "Votações do Plenário",
  subtitulo: "Fonte: Câmara",
  self: "https://x.dev/feeds/votacoes.xml",
  pagina: "https://x.dev/votacoes",
  entradas: [
    { id: "votacao/1", titulo: "PL 1/2025 & outros <b>", link: "https://x.dev/votacoes/1", atualizado: "2025-01-02", conteudo: "a" },
    { id: "votacao/2", titulo: "PL 2/2025", link: "https://x.dev/votacoes/2", atualizado: "2025-03-04", conteudo: "b", categoria: "voto" },
  ],
};

describe("atom", () => {
  it("ids tag: estáveis e datas RFC 3339", () => {
    expect(idTag("x.dev", "votacao/1")).toBe("tag:x.dev,2026-10-21:votacao/1");
    expect(rfc3339Instant("2025-01-02")).toBe("2025-01-02T00:00:00-03:00");
    expect(rfc3339Instant("2025-01-02T12:00:00Z")).toBe("2025-01-02T12:00:00.000Z");
    expect(rfc3339Instant("2026-08-24T19:32:12")).toBe("2026-08-24T19:32:12-03:00");
    expect(rfc3339Instant("2026-08-24T19:32")).toBe("2026-08-24T19:32:00-03:00");
  });

  it("entradas da mais recente para a mais antiga, feed/updated igual à mais recente, texto escapado", () => {
    const xml = generateAtom(FEED, "x.dev");
    expect(xml.indexOf("votacao/2")).toBeLessThan(xml.indexOf("votacao/1"));
    expect(xml).toContain("<updated>2025-03-04T00:00:00-03:00</updated>\n  <author>");
    expect(xml).toContain("<title>PL 1/2025 &amp; outros &lt;b&gt;</title>");
    expect(xml).toContain('<category term="voto"/>');
    expect(xml.startsWith('<?xml version="1.0" encoding="utf-8"?>')).toBe(true);
  });
});
