/** Tipos do domínio gastos: panorama da cota parlamentar, fornecedores. */
import type { DeputadoRef } from "./comum";

export type ValorMes = { mes: number; total: number };
export type Categoria = { id: number; nome: string; total: number; lancamentos: number };
export type GastoDeputado = { deputado: DeputadoRef; total: number; lancamentos: number };
export type GastoPartido = { partido: string; total: number; deputados: number; mediaPorDeputado: number };

export type PanoramaGastos = {
  ano: number;
  mes: number | null;
  total: number;
  lancamentos: number;
  deputados: number;
  mediaPorDeputado: number;
  serieMensal: ValorMes[];
  porCategoria: Categoria[];
  maioresDeputados: GastoDeputado[];
  porPartido: GastoPartido[];
  /** Todos os deputados com gasto no filtro, do maior para o menor. */
  porDeputado: GastoDeputado[];
  porUf: { uf: string; total: number; deputados: number; mediaPorDeputado: number }[];
};

export type Fornecedor = {
  id: number;
  nome: string;
  cnpjCpf: string | null;
  total: number;
  lancamentos: number;
  deputados: number;
};

export type FornecedorDetalhe = {
  id: number;
  nome: string;
  cnpjCpf: string | null;
  ano: number;
  total: number;
  lancamentos: number;
  porDeputado: GastoDeputado[];
  serieMensal: ValorMes[];
  porCategoria: Categoria[];
};
