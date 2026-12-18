import { describe, expect, it } from "vitest";
import { abnt, termYears, apa, bibtex, bibtexKey, datasetsSummary, latestLoad, selectLoads, type DataLoad, type Citation } from "~/lib/citation";

const SHA = "4f1c".padEnd(64, "0");
const LOADS: DataLoad[] = [
  { recurso: "despesas", ano: 2024, concluidaEm: "2026-10-18T12:00:00Z", sha256: SHA, origem: "https://www.camara.leg.br/cotas/Ano-2024.csv.zip" },
  { recurso: "despesas", ano: 2025, concluidaEm: "2026-10-19T17:05:01Z", sha256: SHA, origem: "https://www.camara.leg.br/cotas/Ano-2025.csv.zip" },
  { recurso: "deputados", ano: null, concluidaEm: "2026-10-19T17:01:10Z", sha256: SHA },
  { recurso: "votacoes", ano: 2025, concluidaEm: "2026-10-19T17:04:00Z", sha256: SHA },
];

const CITATION: Citation = {
  title: "Fulano (PL-SP): gastos da cota parlamentar em 2025",
  link: "https://nexopublico.app.br/deputados/220593?ano=2025&legislatura=57",
  accessedAt: "2026-10-21",
  loads: selectLoads(LOADS, ["deputados", "despesas"], [2025]),
};

describe("selectLoads", () => {
  it("filters resources and years, keeps registries and sorts by resource order", () => {
    expect(CITATION.loads.map((c) => `${c.recurso}:${c.ano}`)).toEqual(["deputados:null", "despesas:2025"]);
  });

  it("without years, includes all", () => {
    expect(selectLoads(LOADS, ["despesas"]).map((c) => c.ano)).toEqual([2024, 2025]);
  });
});

describe("formats", () => {
  it("ABNT", () => {
    expect(abnt(CITATION)).toBe(
      "NEXOPÚBLICO. Fulano (PL-SP): gastos da cota parlamentar em 2025. Responsável: Gustavo Machado. [S. l.], 2026. " +
        "Dados da Câmara dos Deputados (Deputados; Despesas da cota 2025), carga de 19 out. 2026. " +
        "Disponível em: https://nexopublico.app.br/deputados/220593?ano=2025&legislatura=57. Acesso em: 21 out. 2026.",
    );
  });

  it("APA", () => {
    expect(apa(CITATION)).toBe(
      "NexoPúblico. (2026). Fulano (PL-SP): gastos da cota parlamentar em 2025 " +
        "[Dados da Câmara dos Deputados (Deputados; Despesas da cota 2025), carga de 19 de outubro de 2026]. " +
        "Recuperado em 21 de outubro de 2026, de https://nexopublico.app.br/deputados/220593?ano=2025&legislatura=57",
    );
  });

  it("BibTeX with escaping and hashes", () => {
    const b = bibtex({ ...CITATION, title: "Gastos de 100% & mais_um {x}" });
    expect(b).toContain("@misc{nexopublico-deputados-220593-ano-2025-legislatura-57,");
    expect(b).toContain("title = {{Gastos de 100\\% \\& mais\\_um \\{x\\}}},");
    expect(b).toContain("editor = {Machado, Gustavo},");
    expect(b).toContain("url = {https://nexopublico.app.br/deputados/220593?ano=2025&legislatura=57},");
    expect(b).toContain(`Despesas da cota 2025: SHA-256 ${SHA}`);
    expect(b.trim().endsWith("}")).toBe(true);
  });
});

describe("helpers", () => {
  it("summarizes years as a range", () => {
    expect(datasetsSummary(LOADS)).toBe("Despesas da cota 2024–2025; Deputados; Votações 2025");
  });

  it("range of data loads on different days", () => {
    const c = { ...CITATION, loads: selectLoads(LOADS, ["despesas"]) };
    expect(abnt(c)).toContain("Dados da Câmara dos Deputados (Despesas da cota 2024–2025), cargas de 18 out. 2026 a 19 out. 2026.");
  });

  it("years of a legislative term, capped at the current year", () => {
    const terms = [
      { id: 56, inicio: "2019-02-01", fim: "2023-01-31" },
      { id: 57, inicio: "2023-02-01", fim: "2027-01-31" },
      { id: 58, inicio: "2027-02-01", fim: null },
    ];
    expect(termYears(terms, 56, 2026)).toEqual([2019, 2020, 2021, 2022, 2023]);
    expect(termYears(terms, 57, 2026)).toEqual([2023, 2024, 2025, 2026]);
    expect(termYears(terms, 58, 2028)).toEqual([2027, 2028]);
    expect(termYears(terms, 40, 2026)).toBeUndefined();
  });

  it("BibTeX key without accents", () => {
    expect(bibtexKey("https://x.dev/votações/2589598-15")).toBe("nexopublico-votacoes-2589598-15");
  });
});

describe("latestLoad", () => {
  it("is the most recent completion time, skipping loads that have not finished", () => {
    const loads = [
      { concluidaEm: "2026-12-15T10:00:00Z" },
      { concluidaEm: null },
      { concluidaEm: "2026-12-16T18:00:00Z" },
      { concluidaEm: "2026-12-14T23:59:00Z" },
    ];
    expect(latestLoad(loads)).toBe("2026-12-16T18:00:00Z");
  });

  it("is null without a finished load", () => {
    expect(latestLoad([])).toBeNull();
    expect(latestLoad([{ concluidaEm: null }])).toBeNull();
  });
});
