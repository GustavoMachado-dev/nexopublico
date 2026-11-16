/** Tipos do domínio gastos: panorama da cota parlamentar, fornecedores. */
import type { DeputyRef } from "./comum";

export type MonthValue = { mes: number; total: number };
export type Category = { id: number; nome: string; total: number; lancamentos: number };
export type DeputySpending = { deputado: DeputyRef; total: number; lancamentos: number };
export type PartySpending = { partido: string; total: number; deputados: number; mediaPorDeputado: number };

export type SpendingOverview = {
  ano: number;
  mes: number | null;
  total: number;
  lancamentos: number;
  deputados: number;
  mediaPorDeputado: number;
  serieMensal: MonthValue[];
  porCategoria: Category[];
  maioresDeputados: DeputySpending[];
  porPartido: PartySpending[];
  /** Todos os deputados com gasto no filtro, do maior para o menor. */
  porDeputado: DeputySpending[];
  porUf: { uf: string; total: number; deputados: number; mediaPorDeputado: number }[];
};

export type Supplier = {
  id: number;
  nome: string;
  cnpjCpf: string | null;
  total: number;
  lancamentos: number;
  deputados: number;
};

export type SupplierDetail = {
  id: number;
  nome: string;
  cnpjCpf: string | null;
  ano: number;
  total: number;
  lancamentos: number;
  porDeputado: DeputySpending[];
  serieMensal: MonthValue[];
  porCategoria: Category[];
};
