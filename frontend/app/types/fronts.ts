/** Types of the parliamentary fronts domain: list and detail (members, composition by party). */
import type { DeputyRef } from "./common";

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
