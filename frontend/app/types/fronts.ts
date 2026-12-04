/**
 * Types of the parliamentary fronts domain: list and detail (members, composition by party).
 *
 * @module ~/types/fronts
 * @layer contract
 */
import type { DeputyRef } from "./common";

/** A parliamentary front in the list (/api/frentes). */
export type ParliamentaryFront = { id: number; titulo: string; legislatura: number; coordenador: string | null; membros: number };

/** A parliamentary front's page data (/api/frentes/{id}). */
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
