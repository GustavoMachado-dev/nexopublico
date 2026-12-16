import { describe, expect, it } from "vitest";
import { compactCurrency, deputyName, deputyTitle, firstUpper, htmlToText } from "./format";

const bare = (s: string) => s.replace(/\u00a0/g, " ");

describe("compactCurrency", () => {
  it("always one decimal place in mil, mi and bi", () => {
    expect(bare(compactCurrency(486000))).toBe("R$ 486,0 mil");
    expect(bare(compactCurrency(454540))).toBe("R$ 454,5 mil");
    expect(bare(compactCurrency(241_020_951))).toBe("R$ 241,0 mi");
    expect(bare(compactCurrency(2_300_000_000))).toBe("R$ 2,3 bi");
  });

  it("below a thousand, a whole number", () => {
    expect(bare(compactCurrency(850.4))).toBe("R$ 850");
    expect(bare(compactCurrency(0))).toBe("R$ 0");
  });

  it("missing", () => {
    expect(compactCurrency(null)).toBe("—");
  });
});

describe("deputyTitle", () => {
  it("follows the sex the Chamber publishes", () => {
    expect(deputyTitle("F")).toBe("Deputada");
    expect(deputyTitle("M")).toBe("Deputado");
  });

  it("neutral when the sex is unknown: never a guessed gender", () => {
    expect(deputyTitle(null)).toBe("Parlamentar");
    expect(deputyTitle(undefined)).toBe("Parlamentar");
    expect(deputyTitle("")).toBe("Parlamentar");
  });
});

describe("htmlToText", () => {
  it("paragraphs become lines, tags and empty paragraphs go away (agenda event of 17/11/2026)", () => {
    const html =
      "<p><strong>A - Apresentação do Relatório Final da Comissão</strong></p><p></p><p><strong>B - Audiência Pública</strong></p>" +
      '<p></p><p></p><p><strong>Tema:</strong> "Auxílio Emergencial"</p><p></p><p><strong>Convidados:</strong></p>';
    expect(htmlToText(html)).toBe('A - Apresentação do Relatório Final da Comissão\nB - Audiência Pública\nTema: "Auxílio Emergencial"\nConvidados:');
  });

  it("decodes entities and turns <br> and list items into lines", () => {
    expect(htmlToText("Sess&atilde;o&nbsp;&amp; pauta<br/>Item&#58; 1&#x2013;2<ul><li>um</li><li>dois</li></ul>")).toBe(
      "Sessão & pauta\nItem: 1–2\n• um\n• dois",
    );
  });

  it("plain text keeps its lines, without the blank ones", () => {
    expect(htmlToText("Reunião deliberativa\r\n\r\n  Pauta  única ")).toBe("Reunião deliberativa\nPauta única");
  });

  it("leaves unknown entities as they are", () => {
    expect(htmlToText("a &foo; b &#0; c")).toBe("a &foo; b &#0; c");
  });
});

describe("firstUpper", () => {
  it("only the first letter, not the one after the hyphen", () => {
    expect(firstUpper("terça-feira")).toBe("Terça-feira");
    expect(firstUpper("")).toBe("");
  });
});

describe("deputyName", () => {
  it("neutral fallback without the name", () => {
    expect(deputyName({ id: 7, nome: null })).toBe("Parlamentar 7");
    expect(deputyName({ id: 7, nome: "Ana" })).toBe("Ana");
  });
});
