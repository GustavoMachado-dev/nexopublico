import { describe, expect, it } from "vitest";
import { situacaoCurta, tituloVotacao } from "./votacao";

const dtq = { id: 2597605, titulo: "DTQ 11/0", ementa: "Destaque de Emenda - PLP 128/2025" };
const plp = { id: 2520670, titulo: "PLP 128/2025", ementa: "Altera a Lei Complementar nº 200, de 30 de agosto de 2023..." };

describe("tituloVotacao", () => {
  it("destaque com proposição afetada: o projeto em primeiro lugar", () => {
    expect(tituloVotacao(dtq, [plp])).toEqual({ principal: "PLP 128/2025", detalhe: "Destaque de Emenda (DTQ 11/0)" });
  });

  it("sem as afetadas, o projeto sai da ementa do destaque", () => {
    expect(tituloVotacao(dtq)).toEqual({ principal: "PLP 128/2025", detalhe: "Destaque de Emenda (DTQ 11/0)" });
  });

  it("votação do próprio projeto", () => {
    expect(tituloVotacao(plp, [plp])).toEqual({ principal: "PLP 128/2025", detalhe: null });
  });

  it("sem objeto", () => {
    expect(tituloVotacao(null)).toEqual({ principal: null, detalhe: null });
    expect(tituloVotacao(null, [plp])).toEqual({ principal: "PLP 128/2025", detalhe: null });
  });
});

describe("situacaoCurta", () => {
  it("o trecho antes do travessão", () => {
    expect(situacaoCurta("Aguardando Designação - Aguardando Devolução de Relator(a) que deixou de ser Membro")).toBe("Aguardando Designação");
    expect(situacaoCurta("Pronta para Pauta")).toBe("Pronta para Pauta");
    expect(situacaoCurta(null)).toBeNull();
  });
});
