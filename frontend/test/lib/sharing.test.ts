import { describe, expect, it } from "vitest";
import { truncate, previewDescription, deputyPreview, sectionPreview, votingPreview, altText } from "~/lib/sharing";
import type { Profile } from "~/types/deputies";
import type { VotingEventDetail } from "~/types/voting";

const indicator = (part: number, total: number) => ({ parte: part, total, percentual: (part / total) * 100 });

const PROFILE = {
  id: 1,
  nome: "Fulano de Tal",
  legislatura: 57,
  mandatoAtual: { partido: "PL", uf: "SP" },
  metricas: { gasto: 1234567.8, presencaVotacoes: indicator(450, 500) },
  comparacao: { camara: { gasto: 1100000, presencaVotacoes: 92.5 }, partido: null },
} as unknown as Profile;

// Words that judge people or conduct must not appear in the previews.
const EVALUATIVE = /suspeit|irregular|escândalo|abus|excess|gastão|ruim|bom|melhor|pior/i;

describe("truncate", () => {
  it("cuts at a word boundary and adds an ellipsis", () => {
    expect(truncate("Institui o Mapa de Vulnerabilidade Educacional como instrumento", 40)).toBe("Institui o Mapa de Vulnerabilidade…");
  });
  it("keeps short text and normalizes spaces", () => {
    expect(truncate("  a   b ", 10)).toBe("a b");
  });
});

describe("deputyPreview", () => {
  const p = deputyPreview(PROFILE);

  it("includes period, unit and the median as reference", () => {
    expect(p.overline).toBe("Câmara dos Deputados · PL-SP · 57ª legislatura");
    expect(p.rows[0]).toEqual({
      label: "Gasto da cota na legislatura",
      value: "R$\u00a01.234.567,80",
      reference: "mediana da Câmara: R$\u00a01.100.000,00",
    });
    expect(p.rows[1].value).toBe("90,0% (450 de 500)");
  });

  it("description up to 160 characters and alt text without evaluative adjectives", () => {
    expect(previewDescription(p).length).toBeLessThanOrEqual(160);
    expect(altText(p)).not.toMatch(EVALUATIVE);
    expect(altText(p)).toContain("Fulano de Tal");
  });
});

describe("votingPreview", () => {
  it("outcome as recorded, and tally", () => {
    const v = {
      data: "2025-12-23",
      orgao: { sigla: "PLEN" },
      descricao: "Aprovado o requerimento.",
      aprovada: true,
      nominal: true,
      placar: { sim: 300, nao: 100, outros: 5 },
      proposicao: { titulo: "REQ 5281/2025" },
    } as unknown as VotingEventDetail;
    const p = votingPreview(v);
    expect(p.overline).toBe("Votação · PLEN · 23/12/2025");
    expect(p.title).toBe("REQ 5281/2025");
    expect(p.rows.map((l) => l.value)).toEqual(["aprovada", "Sim 300 · Não 100 · outros 5"]);
  });
});

describe("sectionPreview", () => {
  it("only known sections", () => {
    expect(sectionPreview("gastos")?.title).toBe("Gastos da cota parlamentar");
    expect(sectionPreview("inexistente")).toBeNull();
  });
});
