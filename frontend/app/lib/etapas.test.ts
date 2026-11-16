import { describe, expect, it } from "vitest";
import { proposalSteps, cameFromSenate } from "./etapas";

const states = (e: ReturnType<typeof proposalSteps>) => e?.map((x) => `${x.nome}:${x.estado[0]}`).join(" ");

describe("etapasDaProposicao", () => {
  it("projeto da Câmara nas comissões", () => {
    expect(states(proposalSteps("PL", "Aguardando Parecer", "CCJC", false))).toBe(
      "Apresentação:c Comissões:a Plenário:f Senado:f Sanção:f",
    );
  });

  it("pronta para pauta: comissão ou Plenário, pelo órgão", () => {
    expect(proposalSteps("PL", "Pronta para Pauta", "CFT", false)?.find((e) => e.estado === "atual")?.nome).toBe("Comissões");
    expect(proposalSteps("PL", "Pronta para Pauta", "PLEN", false)?.find((e) => e.estado === "atual")?.nome).toBe("Plenário");
  });

  it("projeto do Senado aguardando despacho na Câmara", () => {
    expect(states(proposalSteps("PL", "Aguardando Despacho do Presidente da Câmara dos Deputados (Chancela)", "SECAP(SGM)", true))).toBe(
      "Senado (origem):c Chegada à Câmara:a Comissões:f Plenário:f Sanção:f",
    );
  });

  it("PEC termina na promulgação; norma jurídica conclui tudo", () => {
    const e = proposalSteps("PEC", "Transformado em Norma Jurídica", null, false);
    expect(e?.at(-1)).toEqual({ nome: "Promulgação", estado: "concluida" });
    expect(e?.every((x) => x.estado === "concluida")).toBe(true);
  });

  it("sem etapa: arquivada, apensada, tipo fora do rito comum, volta ao Senado", () => {
    expect(proposalSteps("PL", "Arquivada", null, false)).toBeNull();
    expect(proposalSteps("PL", "Tramitando em Conjunto", "CCJC", false)).toBeNull();
    expect(proposalSteps("REQ", "Aguardando Parecer", "CCJC", false)).toBeNull();
    expect(proposalSteps("PL", "Aguardando Apreciação pelo Senado Federal", null, true)).toBeNull();
  });
});

describe("veioDoSenado", () => {
  it("pelo nome do autor", () => {
    expect(cameFromSenate([{ nome: "Senado Federal - Rogério Carvalho" }])).toBe(true);
    expect(cameFromSenate([{ nome: "Ana Pereira" }])).toBe(false);
  });
});
