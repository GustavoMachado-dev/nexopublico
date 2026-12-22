/**
 * Downloadable data as the /dados page shows it: the catalog trimmed to what the page renders, the summary of a
 * dataset's files and the checksum list in the format of `sha256sum`.
 *
 * @module ~/lib/datasets
 * @layer shared
 */
import type { DataCatalog, DataFile, Dataset, FileOrigin } from "~/types/data";

/** Chamber file a downloadable file was generated from, with only the fields the page shows. */
export type SourceFile = Pick<FileOrigin, "recurso" | "ano" | "origem">;

/** One downloadable file (one year); `origens` holds only the Chamber files not shared by every year. */
export type PageFile = Omit<DataFile, "origens"> & { origens: SourceFile[] };

/** A downloadable dataset; `origensComuns` holds the Chamber files every year of it was generated from. */
export type PageDataset = Omit<Dataset, "arquivos"> & { arquivos: PageFile[]; origensComuns: SourceFile[] };

/** The downloadable data catalog as the page receives it. */
export type PageCatalog = Omit<DataCatalog, "conjuntos"> & { conjuntos: PageDataset[] };

/** Identity of a Chamber file: the same resource, year and address, whatever load brought it. */
const sourceKey = (o: SourceFile) => `${o.recurso}|${o.ano ?? ""}|${o.origem ?? ""}`;

/** The Chamber files without repeats: the same file brought by two loads is listed once. */
function distinct(origins: SourceFile[]): SourceFile[] {
  return [...new Map(origins.map((o) => [sourceKey(o), o] as const)).values()];
}

/**
 * Trims the catalog to what the page renders, so the HTML and the hydration data do not carry the rest: drops the
 * load id, SHA-256 and time of each Chamber file, and lists once, on the dataset, the Chamber files shared by every
 * year (in a per-year dataset, the deputies' registry repeats in all 19 files).
 *
 * @param catalog - Catalog from /api/dados.
 */
export function pageCatalog(catalog: DataCatalog): PageCatalog {
  return {
    licenca: catalog.licenca,
    fonte: catalog.fonte,
    conjuntos: catalog.conjuntos.map(({ arquivos, ...dataset }) => {
      const files = arquivos.map((a) => ({
        ...a,
        origens: distinct(a.origens.map(({ recurso, ano, origem }) => ({ recurso, ano, origem }))),
      }));
      // A single file keeps its own origins: "shared by every year" only means something with two or more.
      const shared = files.length < 2 ? [] : files[0].origens.filter((o) => files.every((a) => a.origens.some((x) => sourceKey(x) === sourceKey(o))));
      const sharedKeys = new Set(shared.map(sourceKey));
      return {
        ...dataset,
        origensComuns: shared,
        arquivos: files.map((a) => ({ ...a, origens: a.origens.filter((o) => !sharedKeys.has(sourceKey(o))) })),
      };
    }),
  };
}

/** Year range ("2008–2026", or one year) and total bytes of a list of files; null years when there are none. */
export function filesSummary(files: { ano: number; bytes: number }[]) {
  const years = files.map((a) => a.ano);
  const first = Math.min(...years);
  const last = Math.max(...years);
  return {
    years: years.length === 0 ? null : first === last ? `${first}` : `${first}–${last}`,
    bytes: files.reduce((s, a) => s + a.bytes, 0),
  };
}

/** The most recent file of a dataset (the highest year); undefined when it has none. */
export function latestFile<T extends { ano: number }>(files: T[]): T | undefined {
  return files.reduce<T | undefined>((latest, a) => (latest == null || a.ano > latest.ano ? a : latest), undefined);
}

/**
 * Name of a downloaded file, as the API sends it in Content-Disposition.
 *
 * @param dataset - Dataset id (`conjunto`).
 * @param year - Year of the file.
 */
export const downloadName = (dataset: string, year: number) => `nexopublico-${dataset}-${year}.csv.gz`;

/**
 * Checksums of a dataset's files in the format of `sha256sum` (hash, two spaces, file name), newest year first:
 * saved next to the downloads, `sha256sum -c` checks them all at once.
 *
 * @param dataset - Dataset id (`conjunto`).
 * @param files - The dataset's files.
 */
export function checksums(dataset: string, files: { ano: number; sha256: string }[]) {
  return [...files]
    .sort((a, b) => b.ano - a.ano)
    .map((a) => `${a.sha256}  ${downloadName(dataset, a.ano)}`)
    .join("\n");
}

/** Piece of a dataset note: plain text, or a column name or literal value written between backticks. */
export interface NotePart {
  text: string;
  code: boolean;
}

/**
 * Splits a dataset note at its backticks (the catalog marks column names and literal values as `code`, the same
 * markup the data package description accepts as CommonMark). An unpaired backtick stays as text.
 *
 * @param note - One of the dataset's `observacoes`.
 */
export function noteParts(note: string): NotePart[] {
  return note
    .split(/(`[^`]+`)/)
    .filter((piece) => piece !== "")
    .map((piece) =>
      piece.length > 2 && piece.startsWith("`") && piece.endsWith("`") ? { text: piece.slice(1, -1), code: true } : { text: piece, code: false },
    );
}

/** A dataset note as plain text, without the backticks, for places that show no markup (schema.org description). */
export const plainNote = (note: string) =>
  noteParts(note)
    .map((part) => part.text)
    .join("");
