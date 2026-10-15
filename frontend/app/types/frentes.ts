/** Tipos do domínio frentes: listagem e detalhe (membros, composição por partido). */
import type { DeputadoRef } from "./comum";

export type Frente = { id: number; titulo: string; legislatura: number; coordenador: string | null; membros: number };

export type FrenteDetalhe = {
  id: number;
  titulo: string;
  legislatura: number;
  criacao: string | null;
  telefone: string | null;
  situacao: string | null;
  urlDocumento: string | null;
  coordenador: DeputadoRef | null;
  membros: { deputado: DeputadoRef; cargo: string | null }[];
  porPartido: { partido: string; membros: number }[];
};
