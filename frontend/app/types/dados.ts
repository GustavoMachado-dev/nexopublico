/** Tipos da base para download (/api/dados). */

export type OrigemArquivo = {
  cargaId: number;
  recurso: string;
  ano: number | null;
  origem: string | null;
  sha256: string | null;
  concluidaEm: string | null;
};

export type ArquivoDados = {
  ano: number;
  /** Relativo à API pública. */
  url: string;
  linhas: number;
  bytes: number;
  sha256: string;
  geradaEm: string;
  origens: OrigemArquivo[];
};

export type ConjuntoDados = {
  conjunto: string;
  titulo: string;
  descricao: string;
  observacoes: string[];
  campos: { nome: string; tipo: string; descricao: string }[];
  /** Pacote de dados (datapackage.json), relativo à API pública. */
  dicionario: string;
  arquivos: ArquivoDados[];
};

export type CatalogoDados = {
  licenca: { nome: string; url: string };
  fonte: string;
  conjuntos: ConjuntoDados[];
};
