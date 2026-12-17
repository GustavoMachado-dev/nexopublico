import { describe, expect, it } from "vitest";
import { shortStatus, votingTitle } from "~/lib/voting";

const dtq = { id: 2597605, titulo: "DTQ 11/0", ementa: "Destaque de Emenda - PLP 128/2025" };
const plp = { id: 2520670, titulo: "PLP 128/2025", ementa: "Altera a Lei Complementar nº 200, de 30 de agosto de 2023..." };

describe("votingTitle", () => {
  it("amendment highlight with an affected proposal: the bill comes first", () => {
    expect(votingTitle(dtq, [plp])).toEqual({ principal: "PLP 128/2025", detail: "Destaque de Emenda (DTQ 11/0)" });
  });

  it("without the affected ones, the bill comes from the highlight's summary", () => {
    expect(votingTitle(dtq)).toEqual({ principal: "PLP 128/2025", detail: "Destaque de Emenda (DTQ 11/0)" });
  });

  it("voting event on the bill itself", () => {
    expect(votingTitle(plp, [plp])).toEqual({ principal: "PLP 128/2025", detail: null });
  });

  it("no object", () => {
    expect(votingTitle(null)).toEqual({ principal: null, detail: null });
    expect(votingTitle(null, [plp])).toEqual({ principal: "PLP 128/2025", detail: null });
  });
});

describe("shortStatus", () => {
  it("the part before the dash", () => {
    expect(shortStatus("Aguardando Designação - Aguardando Devolução de Relator(a) que deixou de ser Membro")).toBe("Aguardando Designação");
    expect(shortStatus("Pronta para Pauta")).toBe("Pronta para Pauta");
    expect(shortStatus(null)).toBeNull();
  });
});
