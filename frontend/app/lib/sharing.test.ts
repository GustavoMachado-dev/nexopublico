import { describe, expect, it } from "vitest";
import { truncate, previewDescription, deputyPreview, sectionPreview, votingPreview, altText } from "./sharing";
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

describe("cortar", () => {
  it("corta em fronteira de palavra e acrescenta reticências", () => {
    expect(truncate("Institui o Mapa de Vulnerabilidade Educacional como instrumento", 40)).toBe("Institui o Mapa de Vulnerabilidade…");
  });
  it("mantém texto curto e normaliza espaços", () => {
    expect(truncate("  a   b ", 10)).toBe("a b");
  });
});

describe("previaDeputado", () => {
  const p = deputyPreview(PROFILE);

  it("traz período, unidade e a mediana como referência", () => {
    expect(p.overline).toBe("Câmara dos Deputados · PL-SP · 57ª legislatura");
    expect(p.rows[0]).toEqual({
      label: "Gasto da cota na legislatura",
      value: "R$\u00a01.234.567,80",
      reference: "mediana da Câmara: R$\u00a01.100.000,00",
    });
    expect(p.rows[1].value).toBe("90,0% (450 de 500)");
  });

  it("descrição até 160 caracteres e texto alternativo sem adjetivos avaliativos", () => {
    expect(previewDescription(p).length).toBeLessThanOrEqual(160);
    expect(altText(p)).not.toMatch(EVALUATIVE);
    expect(altText(p)).toContain("Fulano de Tal");
  });
});

describe("previaVotacao", () => {
  it("resultado como registrado e placar", () => {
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

describe("previaSecao", () => {
  it("só seções conhecidas", () => {
    expect(sectionPreview("gastos")?.title).toBe("Gastos da cota parlamentar");
    expect(sectionPreview("inexistente")).toBeNull();
  });
});
