/** Types of the spending domain: allowance (CEAP) overview, suppliers. */
import type { DeputyRef } from "./common";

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
  /** All deputies with spending in the filter, from highest to lowest. */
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
