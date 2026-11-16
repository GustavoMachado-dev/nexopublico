/** Types of the downloadable data (/api/dados). */

export type FileOrigin = {
  cargaId: number;
  recurso: string;
  ano: number | null;
  origem: string | null;
  sha256: string | null;
  concluidaEm: string | null;
};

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

export type DataCatalog = {
  licenca: { nome: string; url: string };
  fonte: string;
  conjuntos: Dataset[];
};
