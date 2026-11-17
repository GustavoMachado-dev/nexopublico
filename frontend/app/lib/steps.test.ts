import { describe, expect, it } from "vitest";
import { proposalSteps, cameFromSenate } from "./steps";

const states = (e: ReturnType<typeof proposalSteps>) => e?.map((x) => `${x.name}:${x.state[0]}`).join(" ");

describe("proposalSteps", () => {
  it("Chamber bill in committees", () => {
    expect(states(proposalSteps("PL", "Aguardando Parecer", "CCJC", false))).toBe(
      "Apresentação:c Comissões:a Plenário:f Senado:f Sanção:f",
    );
  });

  it("ready for the agenda: committee or Plenary, by body", () => {
    expect(proposalSteps("PL", "Pronta para Pauta", "CFT", false)?.find((e) => e.state === "atual")?.name).toBe("Comissões");
    expect(proposalSteps("PL", "Pronta para Pauta", "PLEN", false)?.find((e) => e.state === "atual")?.name).toBe("Plenário");
  });

  it("Senate bill awaiting dispatch in the Chamber", () => {
    expect(states(proposalSteps("PL", "Aguardando Despacho do Presidente da Câmara dos Deputados (Chancela)", "SECAP(SGM)", true))).toBe(
      "Senado (origem):c Chegada à Câmara:a Comissões:f Plenário:f Sanção:f",
    );
  });

  it("PEC ends at promulgation; an enacted law completes everything", () => {
    const e = proposalSteps("PEC", "Transformado em Norma Jurídica", null, false);
    expect(e?.at(-1)).toEqual({ name: "Promulgação", state: "concluida" });
    expect(e?.every((x) => x.state === "concluida")).toBe(true);
  });

  it("no step: archived, attached, kind outside the regular procedure, back to the Senate", () => {
    expect(proposalSteps("PL", "Arquivada", null, false)).toBeNull();
    expect(proposalSteps("PL", "Tramitando em Conjunto", "CCJC", false)).toBeNull();
    expect(proposalSteps("REQ", "Aguardando Parecer", "CCJC", false)).toBeNull();
    expect(proposalSteps("PL", "Aguardando Apreciação pelo Senado Federal", null, true)).toBeNull();
  });
});

describe("cameFromSenate", () => {
  it("by the author's name", () => {
    expect(cameFromSenate([{ nome: "Senado Federal - Rogério Carvalho" }])).toBe(true);
    expect(cameFromSenate([{ nome: "Ana Pereira" }])).toBe(false);
  });
});
