import { describe, expect, it } from "vitest";
import { shortStatus, votingTitle } from "./votacao";

const dtq = { id: 2597605, titulo: "DTQ 11/0", ementa: "Destaque de Emenda - PLP 128/2025" };
const plp = { id: 2520670, titulo: "PLP 128/2025", ementa: "Altera a Lei Complementar nº 200, de 30 de agosto de 2023..." };

describe("tituloVotacao", () => {
  it("destaque com proposição afetada: o projeto em primeiro lugar", () => {
    expect(votingTitle(dtq, [plp])).toEqual({ principal: "PLP 128/2025", detalhe: "Destaque de Emenda (DTQ 11/0)" });
  });

  it("sem as afetadas, o projeto sai da ementa do destaque", () => {
    expect(votingTitle(dtq)).toEqual({ principal: "PLP 128/2025", detalhe: "Destaque de Emenda (DTQ 11/0)" });
  });

  it("votação do próprio projeto", () => {
    expect(votingTitle(plp, [plp])).toEqual({ principal: "PLP 128/2025", detalhe: null });
  });

  it("sem objeto", () => {
    expect(votingTitle(null)).toEqual({ principal: null, detalhe: null });
    expect(votingTitle(null, [plp])).toEqual({ principal: "PLP 128/2025", detalhe: null });
  });
});

describe("situacaoCurta", () => {
  it("o trecho antes do travessão", () => {
    expect(shortStatus("Aguardando Designação - Aguardando Devolução de Relator(a) que deixou de ser Membro")).toBe("Aguardando Designação");
    expect(shortStatus("Pronta para Pauta")).toBe("Pronta para Pauta");
    expect(shortStatus(null)).toBeNull();
  });
});
