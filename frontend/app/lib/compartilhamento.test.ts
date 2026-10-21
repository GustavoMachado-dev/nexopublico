import { describe, expect, it } from "vitest";
import { cortar, descricaoPrevia, previaDeputado, previaSecao, previaVotacao, textoAlternativo } from "./compartilhamento";
import type { Perfil } from "~/types/deputados";
import type { VotacaoDetalhe } from "~/types/votacoes";

const indicador = (parte: number, total: number) => ({ parte, total, percentual: (parte / total) * 100 });

const PERFIL = {
  id: 1,
  nome: "Fulano de Tal",
  legislatura: 57,
  mandatoAtual: { partido: "PL", uf: "SP" },
  metricas: { gasto: 1234567.8, presencaVotacoes: indicador(450, 500) },
  comparacao: { camara: { gasto: 1100000, presencaVotacoes: 92.5 }, partido: null },
} as unknown as Perfil;

// Palavras que avaliam pessoas ou condutas não podem aparecer nas prévias.
const AVALIATIVAS = /suspeit|irregular|escândalo|abus|excess|gastão|ruim|bom|melhor|pior/i;

describe("cortar", () => {
  it("corta em fronteira de palavra e acrescenta reticências", () => {
    expect(cortar("Institui o Mapa de Vulnerabilidade Educacional como instrumento", 40)).toBe("Institui o Mapa de Vulnerabilidade…");
  });
  it("mantém texto curto e normaliza espaços", () => {
    expect(cortar("  a   b ", 10)).toBe("a b");
  });
});

describe("previaDeputado", () => {
  const p = previaDeputado(PERFIL);

  it("traz período, unidade e a mediana como referência", () => {
    expect(p.sobretitulo).toBe("Câmara dos Deputados · PL-SP · 57ª legislatura");
    expect(p.linhas[0]).toEqual({
      rotulo: "Gasto da cota na legislatura",
      valor: "R$\u00a01.234.567,80",
      referencia: "mediana da Câmara: R$\u00a01.100.000,00",
    });
    expect(p.linhas[1].valor).toBe("90,0% (450 de 500)");
  });

  it("descrição até 160 caracteres e texto alternativo sem adjetivos avaliativos", () => {
    expect(descricaoPrevia(p).length).toBeLessThanOrEqual(160);
    expect(textoAlternativo(p)).not.toMatch(AVALIATIVAS);
    expect(textoAlternativo(p)).toContain("Fulano de Tal");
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
    } as unknown as VotacaoDetalhe;
    const p = previaVotacao(v);
    expect(p.sobretitulo).toBe("Votação · PLEN · 23/12/2025");
    expect(p.titulo).toBe("REQ 5281/2025");
    expect(p.linhas.map((l) => l.valor)).toEqual(["aprovada", "Sim 300 · Não 100 · outros 5"]);
  });
});

describe("previaSecao", () => {
  it("só seções conhecidas", () => {
    expect(previaSecao("gastos")?.titulo).toBe("Gastos da cota parlamentar");
    expect(previaSecao("inexistente")).toBeNull();
  });
});
