import { describe, expect, it } from "vitest";
import { checksums, downloadName, filesSummary, latestFile, noteParts, pageCatalog, plainNote } from "~/lib/datasets";
import type { DataCatalog, DataFile, FileOrigin } from "~/types/data";

const origin = (cargaId: number, recurso: string, ano: number | null, origem: string | null): FileOrigin => ({
  cargaId,
  recurso,
  ano,
  origem,
  sha256: "f".repeat(64),
  concluidaEm: "2026-12-16T18:00:00Z",
});

const file = (ano: number, origens: FileOrigin[]): DataFile => ({
  ano,
  url: `/api/dados/votos/${ano}.csv.gz`,
  linhas: 10,
  bytes: 1000,
  sha256: `${ano}`.padEnd(64, "a"),
  geradaEm: "2026-12-16T19:00:00Z",
  origens,
});

const catalog = (arquivos: DataFile[]): DataCatalog => ({
  licenca: { nome: "CC-BY-4.0", url: "https://creativecommons.org/licenses/by/4.0/" },
  fonte: "https://dadosabertos.camara.leg.br",
  conjuntos: [
    { conjunto: "votos", titulo: "Votos", descricao: "d", observacoes: [], campos: [], dicionario: "/api/dados/votos/datapackage.json", arquivos },
  ],
});

describe("pageCatalog", () => {
  it("lists once the Chamber files shared by every year, even from different loads, and keeps the per-year ones", () => {
    const registry = "https://dadosabertos.camara.leg.br/arquivos/deputados/csv/deputados.csv";
    const result = pageCatalog(
      catalog([
        file(2023, [origin(2, "deputados", null, registry), origin(10, "votacoes_votos", 2023, "https://x/votos-2023.csv")]),
        file(2024, [origin(7, "deputados", null, registry), origin(11, "votacoes_votos", 2024, "https://x/votos-2024.csv")]),
      ]),
    );
    const [dataset] = result.conjuntos;
    expect(dataset.origensComuns).toEqual([{ recurso: "deputados", ano: null, origem: registry }]);
    expect(dataset.arquivos.map((a) => a.origens)).toEqual([
      [{ recurso: "votacoes_votos", ano: 2023, origem: "https://x/votos-2023.csv" }],
      [{ recurso: "votacoes_votos", ano: 2024, origem: "https://x/votos-2024.csv" }],
    ]);
  });

  it("lists a Chamber file brought by two loads once, in the file and among the shared ones", () => {
    const registry = "https://dadosabertos.camara.leg.br/arquivos/deputados/csv/deputados.csv";
    const [dataset] = pageCatalog(
      catalog([
        file(2023, [origin(2, "deputados", null, registry), origin(5, "deputados", null, registry)]),
        file(2024, [origin(7, "deputados", null, registry), origin(9, "votacoes", 2024, null), origin(12, "votacoes", 2024, null)]),
      ]),
    ).conjuntos;
    expect(dataset.origensComuns).toEqual([{ recurso: "deputados", ano: null, origem: registry }]);
    expect(dataset.arquivos.map((a) => a.origens)).toEqual([[], [{ recurso: "votacoes", ano: 2024, origem: null }]]);

    const [single] = pageCatalog(catalog([file(2024, [origin(9, "votacoes", 2024, null), origin(12, "votacoes", 2024, null)])])).conjuntos;
    expect(single.arquivos[0].origens).toEqual([{ recurso: "votacoes", ano: 2024, origem: null }]);
  });

  it("drops the load id, hash and time of the Chamber files and keeps the file fields", () => {
    const [dataset] = pageCatalog(catalog([file(2024, [origin(3, "votacoes", 2024, null)])])).conjuntos;
    const [a] = dataset.arquivos;
    expect(a).toEqual({ ...file(2024, []), origens: [{ recurso: "votacoes", ano: 2024, origem: null }] });
    expect(dataset.origensComuns).toEqual([]);
    expect(dataset.dicionario).toBe("/api/dados/votos/datapackage.json");
  });

  it("dataset without files", () => {
    const [dataset] = pageCatalog(catalog([])).conjuntos;
    expect(dataset.arquivos).toEqual([]);
    expect(dataset.origensComuns).toEqual([]);
  });
});

describe("filesSummary", () => {
  it("year range and total bytes", () => {
    expect(
      filesSummary([
        { ano: 2010, bytes: 5 },
        { ano: 2008, bytes: 7 },
      ]),
    ).toEqual({ years: "2008–2010", bytes: 12 });
  });

  it("one year, and no files", () => {
    expect(filesSummary([{ ano: 2024, bytes: 1 }]).years).toBe("2024");
    expect(filesSummary([])).toEqual({ years: null, bytes: 0 });
  });
});

describe("latestFile", () => {
  it("highest year, whatever the order", () => {
    expect(latestFile([{ ano: 2008 }, { ano: 2026 }, { ano: 2020 }])).toEqual({ ano: 2026 });
    expect(latestFile([])).toBeUndefined();
  });
});

describe("checksums", () => {
  it("sha256sum format, newest year first, with the downloaded file names", () => {
    expect(downloadName("votos", 2024)).toBe("nexopublico-votos-2024.csv.gz");
    expect(
      checksums("votos", [
        { ano: 2023, sha256: "aa" },
        { ano: 2024, sha256: "bb" },
      ]),
    ).toBe("bb  nexopublico-votos-2024.csv.gz\naa  nexopublico-votos-2023.csv.gz");
  });
});

describe("noteParts", () => {
  it("marks the text between backticks as code and keeps the rest as text", () => {
    expect(noteParts("`ano` e `mes` são a competência")).toEqual([
      { text: "ano", code: true },
      { text: " e ", code: false },
      { text: "mes", code: true },
      { text: " são a competência", code: false },
    ]);
    expect(noteParts("começam com `=` ou `@`.")).toEqual([
      { text: "começam com ", code: false },
      { text: "=", code: true },
      { text: " ou ", code: false },
      { text: "@", code: true },
      { text: ".", code: false },
    ]);
  });

  it("leaves an unpaired backtick as text, and plainNote drops only the paired ones", () => {
    expect(noteParts("um ` solto")).toEqual([{ text: "um ` solto", code: false }]);
    expect(plainNote("`deputado_id` vem vazio, e um ` solto fica")).toBe("deputado_id vem vazio, e um ` solto fica");
  });
});
