import { describe, expect, it } from "vitest";
import { generateCsv, type CsvColumn } from "~/lib/csv";

type Row = { text: string | null; value?: number };
const columns: CsvColumn<Row>[] = [
  { title: "Texto", value: (r) => r.text },
  { title: "Valor", value: (r) => r.value },
];
/** The CSV lines of the rows, without the BOM and the header. */
const lines = (rows: Row[]) => generateCsv(rows, columns).slice(1).split("\r\n").slice(1, -1);

describe("generateCsv", () => {
  it("starts with the UTF-8 BOM and ends every line, header included, with CRLF", () => {
    expect(generateCsv([{ text: "a", value: 1 }], columns)).toBe("\uFEFFTexto;Valor\r\na;1\r\n");
  });

  it("writes decimals with a comma and leaves a missing value empty", () => {
    expect(lines([{ text: null, value: 1234.5 }, { text: "x" }])).toEqual([";1234,5", "x;"]);
  });

  it("keeps a negative number as a number", () => {
    expect(lines([{ text: "x", value: -10.25 }])).toEqual(["x;-10,25"]);
  });

  it("prefixes text that a spreadsheet would run as a formula with an apostrophe", () => {
    expect(lines([{ text: "=HYPERLINK(1)" }, { text: "+55" }, { text: "-1" }, { text: "@SUM(A1)" }, { text: "\tx" }])).toEqual([
      "'=HYPERLINK(1);",
      "'+55;",
      "'-1;",
      "'@SUM(A1);",
      "'\tx;",
    ]);
    expect(lines([{ text: "a=b" }])).toEqual(["a=b;"]);
  });

  it("quotes text with a semicolon, a quote or a line break, doubling the quotes", () => {
    expect(lines([{ text: "a;b" }, { text: 'diz "sim"' }])).toEqual(['"a;b";', '"diz ""sim""";']);
    expect(generateCsv([{ text: "linha 1\nlinha 2" }, { text: "fim\r" }], columns)).toBe('\uFEFFTexto;Valor\r\n"linha 1\nlinha 2";\r\n"fim\r";\r\n');
  });

  it("quotes and neutralizes a formula hidden behind a carriage return", () => {
    expect(generateCsv([{ text: "\r=1" }], columns)).toBe('\uFEFFTexto;Valor\r\n"\'\r=1";\r\n');
  });
});
