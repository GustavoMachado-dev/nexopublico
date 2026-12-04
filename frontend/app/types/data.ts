/**
 * Types of the downloadable data (/api/dados).
 *
 * @module ~/types/data
 * @layer contract
 */

/** A Chamber data load a downloadable file was generated from. */
export type FileOrigin = {
  cargaId: number;
  recurso: string;
  ano: number | null;
  origem: string | null;
  sha256: string | null;
  concluidaEm: string | null;
};

/** One downloadable file of a dataset (one year), with size, rows and SHA-256. */
export type DataFile = {
  ano: number;
  /** Relative to the public API. */
  url: string;
  linhas: number;
  bytes: number;
  sha256: string;
  geradaEm: string;
  origens: FileOrigin[];
};

/** A downloadable dataset: description, fields, dictionary and files. */
export type Dataset = {
  conjunto: string;
  titulo: string;
  descricao: string;
  observacoes: string[];
  campos: { nome: string; tipo: string; descricao: string }[];
  /** Data package (datapackage.json), relative to the public API. */
  dicionario: string;
  arquivos: DataFile[];
};

/** The downloadable data catalog (/api/dados): license, source and datasets. */
export type DataCatalog = {
  licenca: { nome: string; url: string };
  fonte: string;
  conjuntos: Dataset[];
};
