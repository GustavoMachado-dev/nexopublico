/**
 * Types of the spending domain: allowance (CEAP) overview, suppliers.
 *
 * @module ~/types/spending
 * @layer contract
 */
import type { DeputyRef } from "./common";

/** Total of one month. */
export type MonthValue = { mes: number; total: number };
/** Total and entries of an expense category. */
export type Category = { id: number; nome: string; total: number; lancamentos: number };
/** Total and entries of one deputy. */
export type DeputySpending = { deputado: DeputyRef; total: number; lancamentos: number };
/** Total, deputies and average per deputy of one party. */
export type PartySpending = { partido: string; total: number; deputados: number; mediaPorDeputado: number };

/** Allowance spending overview (/api/gastos). */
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

/** A supplier in the list (/api/fornecedores). */
export type Supplier = {
  id: number;
  nome: string;
  cnpjCpf: string | null;
  total: number;
  lancamentos: number;
  deputados: number;
};

/** A supplier's page data (/api/fornecedores/{id}). */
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
