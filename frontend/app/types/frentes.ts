/** Tipos do domínio frentes: listagem e detalhe (membros, composição por partido). */
import type { DeputyRef } from "./comum";

export type ParliamentaryFront = { id: number; titulo: string; legislatura: number; coordenador: string | null; membros: number };

export type ParliamentaryFrontDetail = {
  id: number;
  titulo: string;
  legislatura: number;
  criacao: string | null;
  telefone: string | null;
  situacao: string | null;
  urlDocumento: string | null;
  coordenador: DeputyRef | null;
  membros: { deputado: DeputyRef; cargo: string | null }[];
  porPartido: { partido: string; membros: number }[];
};
