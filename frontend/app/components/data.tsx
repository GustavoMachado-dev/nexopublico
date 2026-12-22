/**
 * Downloadable-data components: the database summary, the dataset index, one dataset with its files and the
 * schema.org structured data that announces the datasets to search engines.
 *
 * @module ~/components/data
 * @layer presentation
 */
import { bytes, instant, number } from "~/lib/format";
import {
  checksums,
  downloadName,
  filesSummary,
  latestFile,
  noteParts,
  plainNote,
  type PageCatalog,
  type PageDataset,
  type SourceFile,
} from "~/lib/datasets";
import { resourceName } from "~/lib/resources";
import { externalLink } from "~/lib/url";
import { IconDownload, IconChevron, IconDocument, IconArrow, IconInfo } from "./icons";
import { CopyText, Section } from "./ui";

interface BaseSummaryProps {
  catalog: PageCatalog;
}

/** Database summary: datasets, years covered, files and size, license. */
export function BaseSummary({ catalog }: BaseSummaryProps) {
  const files = catalog.conjuntos.flatMap((c) => c.arquivos);
  const { years, bytes: total } = filesSummary(files);
  const items: [string, string, string?][] = [
    ["Conjuntos", number(catalog.conjuntos.length)],
    ["Anos", years ?? "—"],
    ["Arquivos", number(files.length), bytes(total)],
    ["Licença", catalog.licenca.nome.replace(/-/g, " ")],
  ];

  return (
    <dl className="card grid grid-cols-2 divide-slate-200 overflow-hidden lg:grid-cols-4 lg:divide-x dark:divide-slate-700">
      {items.map(([label, value, detail]) => (
        <div key={label} className="p-3 sm:p-6">
          <dt className="label">{label}</dt>
          <dd className="mt-1 flex items-baseline gap-2">
            <span className="text-2xl font-semibold tracking-tight tabular-nums">{value}</span>
            {detail && <span className="muted text-sm tabular-nums">{detail}</span>}
          </dd>
        </div>
      ))}
    </dl>
  );
}

interface DatasetIndexProps {
  datasetList: PageDataset[];
}

/** Dataset index: one card per dataset, with an anchor to its section; on phones, without the description. */
export function DatasetIndex({ datasetList }: DatasetIndexProps) {
  return (
    <nav aria-label="Conjuntos">
      <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {datasetList.map((c) => {
          const { years, bytes: total } = filesSummary(c.arquivos);
          return (
            <li key={c.conjunto}>
              <a
                href={`#${c.conjunto}`}
                className="card group flex h-full flex-col gap-2 p-3 transition-colors hover:border-brand-400 sm:p-4 dark:hover:border-brand-600"
              >
                <span className="flex items-start justify-between gap-3">
                  <span className="font-semibold group-hover:text-brand-800 dark:group-hover:text-brand-300">{c.titulo}</span>
                  <IconArrow className="mt-1 size-4 shrink-0 rotate-90 text-slate-400 group-hover:text-brand-600" />
                </span>
                <span className="muted line-clamp-2 text-sm max-sm:hidden">{c.descricao}</span>
                <span className="mt-auto flex flex-wrap gap-1.5 pt-1">
                  {years && <span className="chip tabular-nums">{years}</span>}
                  <span className="chip tabular-nums">{c.campos.length} colunas</span>
                  {total > 0 && <span className="chip tabular-nums">{bytes(total)}</span>}
                </span>
              </a>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}

interface SourceFilesProps {
  origins: SourceFile[];
}

/** Chamber files a download was generated from: a link to the file, or the resource name when it came from the API. */
function SourceFiles({ origins }: SourceFilesProps) {
  return origins.map((o, i) => {
    const url = externalLink(o.origem);
    return (
      <span key={`${o.recurso}-${o.ano}-${o.origem}`} className="break-words">
        {i > 0 && " · "}
        {url ? (
          <a href={url} className="link" rel="noreferrer">
            {url.split("/").at(-1)}
          </a>
        ) : (
          <>
            {resourceName(o.recurso)}
            {o.ano != null && ` ${o.ano}`} (API)
          </>
        )}
      </span>
    );
  });
}

interface DatasetNotesProps {
  dataset: string;
  notes: string[];
}

/** What to know before using a dataset, with column names and literal values shown as code, as in the dictionary. */
function DatasetNotes({ dataset, notes }: DatasetNotesProps) {
  const heading = `notas-${dataset}`;
  return (
    <div className="mb-4 rounded-lg border border-slate-200 bg-slate-50/70 px-3 py-2.5 text-sm dark:border-slate-700 dark:bg-slate-900/40">
      <h3 id={heading} className="mb-1.5 flex items-center gap-1.5 text-xs font-semibold tracking-wide text-slate-600 uppercase dark:text-slate-300">
        <IconInfo className="text-accent-600 dark:text-accent-400" /> Antes de usar
      </h3>
      <ul className="space-y-1.5" aria-labelledby={heading}>
        {notes.map((note) => (
          <li key={note} className="flex gap-2">
            <span aria-hidden="true" className="mt-[0.5625rem] size-1.5 shrink-0 rounded-full bg-accent-500" />
            <span>
              {noteParts(note).map((part, i) =>
                part.code ? (
                  <code key={i} className="rounded bg-slate-200/70 px-1 py-px font-mono text-xs dark:bg-slate-800">
                    {part.text}
                  </code>
                ) : (
                  part.text
                ),
              )}
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}

interface BaseDatasetProps {
  dataset: PageDataset;
  publicApi: string;
}

/**
 * One dataset of the database: a summary with the latest year's download and the data package, then, collapsed in
 * native <details> (they work without JavaScript), every file by year with its Chamber origins and checksums, and
 * the data dictionary. Collapsed, the six datasets fit in a few screens on a phone.
 */
export function BaseDataset({ dataset: c, publicApi }: BaseDatasetProps) {
  const latest = latestFile(c.arquivos);
  const { years, bytes: total } = filesSummary(c.arquivos);
  const files = [...c.arquivos].sort((a, b) => b.ano - a.ano);
  const sums = checksums(c.conjunto, c.arquivos);

  return (
    <Section id={c.conjunto} className="scroll-mt-24" title={c.titulo} description={c.descricao}>
      {c.observacoes.length > 0 && <DatasetNotes dataset={c.conjunto} notes={c.observacoes} />}

      {latest == null ? (
        <p className="muted text-sm">Ainda sem arquivos.</p>
      ) : (
        <>
          <div className="flex flex-wrap items-center gap-2">
            {/* The name says what the file is, also on phones, where the size is not shown. */}
            <a
              href={`${publicApi}${latest.url}`}
              className="btn-primary"
              download
              aria-label={`Baixar ${latest.ano}: ${c.titulo}, CSV comprimido, ${bytes(latest.bytes)}`}
            >
              <IconDownload /> Baixar {latest.ano}
              {/* On phones the size goes away so that both buttons fit on one line; the list by year has it. */}
              <span className="font-normal tabular-nums opacity-80 max-sm:hidden">· {bytes(latest.bytes)}</span>
            </a>
            <a href={`${publicApi}${c.dicionario}`} className="btn" aria-label={`Pacote de dados de ${c.titulo} (JSON)`}>
              <IconDocument /> Pacote de dados
            </a>
            <span className="flex flex-wrap gap-1.5">
              {years && <span className="chip tabular-nums">{years}</span>}
              <span className="chip tabular-nums">{bytes(total)}</span>
              <span className="chip tabular-nums">{c.campos.length} colunas</span>
            </span>
          </div>
        </>
      )}

      <div className="mt-4 divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-700 dark:border-slate-700">
        {latest != null && (
          <details data-files className="group">
            <summary className="flex cursor-pointer list-none items-center justify-between gap-2 px-3 py-2.5 text-sm font-medium pointer-coarse:min-h-11 [&::-webkit-details-marker]:hidden">
              <span>
                Arquivos por ano <span className="muted font-normal">· {number(c.arquivos.length)} anos, CSV comprimido</span>
              </span>
              <IconChevron className="size-4 text-slate-400 transition-transform group-open:rotate-180" />
            </summary>
            <ul
              className="divide-y divide-slate-200 border-t border-slate-200 dark:divide-slate-700 dark:border-slate-700"
              aria-label={`Arquivos de ${c.titulo} por ano`}
            >
              {files.map((a) => (
                <li key={a.ano} className="flex flex-wrap items-center gap-x-3 gap-y-1 px-3 py-2">
                  <span className="w-11 font-semibold tabular-nums">{a.ano}</span>
                  <span className="muted min-w-0 flex-1 text-xs tabular-nums">
                    {bytes(a.bytes)} · {number(a.linhas)} linhas · {instant(a.geradaEm).slice(0, 10)}
                  </span>
                  <a
                    href={`${publicApi}${a.url}`}
                    className="btn"
                    download
                    aria-label={`Baixar CSV de ${a.ano}: ${c.titulo}, comprimido, ${bytes(a.bytes)}`}
                  >
                    CSV
                  </a>
                  {a.origens.length > 0 && (
                    <span className="muted basis-full text-xs">
                      Câmara: <SourceFiles origins={a.origens} />
                    </span>
                  )}
                </li>
              ))}
            </ul>
            <div className="space-y-3 border-t border-slate-200 px-3 py-3 text-xs dark:border-slate-700">
              {c.origensComuns.length > 0 && (
                <p>
                  <span className="muted">Arquivos da Câmara usados em todos os anos: </span>
                  <SourceFiles origins={c.origensComuns} />
                </p>
              )}
              <div>
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <span className="muted">SHA-256 dos arquivos (confira com sha256sum -c)</span>
                  <CopyText
                    value={sums}
                    text="Copiar"
                    label={`Copiar SHA-256 de ${c.titulo}`}
                    copied="Copiado"
                    className="link inline-flex items-center gap-1"
                  />
                </div>
                <pre className="mt-1 rounded bg-slate-50 p-2 font-mono text-[0.6875rem] leading-snug break-all whitespace-pre-wrap dark:bg-slate-900/60">
                  {sums}
                </pre>
              </div>
            </div>
          </details>
        )}

        <details className="group">
          <summary className="flex cursor-pointer list-none items-center justify-between gap-2 px-3 py-2.5 text-sm font-medium pointer-coarse:min-h-11 [&::-webkit-details-marker]:hidden">
            <span>
              Dicionário de dados <span className="muted font-normal">· {c.campos.length} colunas</span>
            </span>
            <IconChevron className="size-4 text-slate-400 transition-transform group-open:rotate-180" />
          </summary>
          <div
            className="overflow-x-auto border-t border-slate-200 dark:border-slate-700"
            tabIndex={0}
            role="region"
            aria-label={`Dicionário de dados de ${c.titulo}, tabela com rolagem lateral`}
          >
            <table className="w-full text-sm">
              <thead>
                <tr className="muted bg-slate-50 text-left dark:bg-slate-900/60">
                  <th scope="col" className="px-3 py-2 font-medium">
                    Coluna
                  </th>
                  <th scope="col" className="px-3 py-2 font-medium">
                    Tipo
                  </th>
                  <th scope="col" className="px-3 py-2 font-medium">
                    Descrição
                  </th>
                </tr>
              </thead>
              <tbody>
                {c.campos.map((field) => (
                  <tr key={field.nome} className="border-t border-slate-200 align-top dark:border-slate-700">
                    <td className="px-3 py-2 whitespace-nowrap">
                      <code className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs dark:bg-slate-800">{field.nome}</code>
                    </td>
                    <td className="muted px-3 py-2 font-mono text-xs">{field.tipo}</td>
                    <td className="px-3 py-2">{field.descricao}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="muted border-t border-slate-200 px-3 py-2.5 text-xs dark:border-slate-700">
            <a href={`${publicApi}${c.dicionario}`} className="link inline-flex items-center gap-1">
              <IconDocument className="size-3.5" /> datapackage.json<span className="sr-only"> de {c.titulo}</span>
            </a>{" "}
            · o mesmo dicionário em formato legível por máquina (Frictionless Data Package)
          </p>
        </details>
      </div>
    </Section>
  );
}

interface StructuredDataProps {
  catalog: PageCatalog;
  siteUrl: string;
  publicApi: string;
}

/**
 * schema.org/Dataset markup for each dataset, read by dataset search engines (Google Dataset Search). The JSON goes
 * in a <script>; "<" is escaped so that no text can close the tag.
 */
export function StructuredData({ catalog, siteUrl, publicApi }: StructuredDataProps) {
  const datasets = catalog.conjuntos
    .filter((c) => c.arquivos.length > 0)
    .map((c) => {
      const years = c.arquivos.map((a) => a.ano);
      return {
        "@context": "https://schema.org",
        "@type": "Dataset",
        name: `${c.titulo} — NexoPúblico`,
        description: `${c.descricao} ${c.observacoes.map(plainNote).join(" ")}`.slice(0, 5000),
        url: `${siteUrl}/dados#${c.conjunto}`,
        license: catalog.licenca.url,
        isAccessibleForFree: true,
        creator: { "@type": "Organization", name: "NexoPúblico", url: siteUrl },
        isBasedOn: catalog.fonte,
        inLanguage: "pt-BR",
        spatialCoverage: { "@type": "Place", name: "Brasil" },
        temporalCoverage: `${Math.min(...years)}/${Math.max(...years)}`,
        dateModified: c.arquivos
          .map((a) => a.geradaEm)
          .sort()
          .at(-1),
        variableMeasured: c.campos.map((field) => field.nome),
        distribution: c.arquivos.map((a) => ({
          "@type": "DataDownload",
          name: downloadName(c.conjunto, a.ano),
          encodingFormat: "text/csv",
          contentUrl: `${publicApi}${a.url}`,
          contentSize: bytes(a.bytes),
        })),
      };
    });
  if (datasets.length === 0) return null;

  return <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(datasets).replace(/</g, "\\u003c") }} />;
}
