import { describe, expect, it } from "vitest";
import { cnpjCpf, compactCurrency, deputyName, deputyTitle, firstUpper, htmlToText, isCpf, yearList } from "~/lib/format";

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

describe("yearList", () => {
  it("joins a run of consecutive years into a range, in any order", () => {
    expect(yearList([2011, 2010, 2009, 2008])).toBe("2008 a 2011");
    expect(yearList([2019])).toBe("2019");
  });

  it("lists separate years", () => {
    expect(yearList([2015, 2009, 2012])).toBe("2009, 2012 e 2015");
    expect(yearList([2021, 2023])).toBe("2021 e 2023");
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

describe("cnpjCpf and isCpf", () => {
  it("formats a CNPJ and a CPF from their digits, with or without punctuation", () => {
    expect(cnpjCpf("12345678000195")).toBe("12.345.678/0001-95");
    expect(cnpjCpf("12.345.678/0001-95")).toBe("12.345.678/0001-95");
    expect(cnpjCpf("12345678909")).toBe("123.456.789-09");
  });

  it("keeps any other value as it came and shows a dash for a missing one", () => {
    expect(cnpjCpf("EX-0001")).toBe("EX-0001");
    expect(cnpjCpf("")).toBe("—");
    expect(cnpjCpf(null)).toBe("—");
  });

  it("tells a CPF (11 digits) from a CNPJ and from nothing", () => {
    expect(isCpf("123.456.789-09")).toBe(true);
    expect(isCpf("12345678000195")).toBe(false);
    expect(isCpf("")).toBe(false);
    expect(isCpf(undefined)).toBe(false);
  });
});
