/**
 * Downloadable-data components: the database summary, the dataset index, one dataset with its files and the
 * schema.org structured data that announces the datasets to search engines.
 *
 * @module ~/components/data
 * @layer presentation
 */
import { bytes, instant, number } from "~/lib/format";
import { resourceName } from "~/lib/resources";
import { externalLink } from "~/lib/url";
import type { DataCatalog, Dataset } from "~/types/data";
import { IconDownload, IconChevron, IconDocument, IconArrow } from "./icons";
import { CopyText, Section } from "./ui";

/** Total bytes and year range of a dataset's files. */
function extension(files: { ano: number; bytes: number }[]) {
  const years = files.map((a) => a.ano);
  return {
    years: years.length ? (Math.min(...years) === Math.max(...years) ? `${years[0]}` : `${Math.min(...years)}–${Math.max(...years)}`) : null,
    bytes: files.reduce((s, a) => s + a.bytes, 0),
  };
}

interface BaseSummaryProps {
  catalog: DataCatalog;
}

/** Database summary: datasets, years covered, files and size, license. */
export function BaseSummary({ catalog }: BaseSummaryProps) {
  const files = catalog.conjuntos.flatMap((c) => c.arquivos);
  const { years, bytes: total } = extension(files);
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
  datasetList: Dataset[];
}

/** Dataset index: one card per dataset, with an anchor to its section. */
export function DatasetIndex({ datasetList }: DatasetIndexProps) {
  return (
    <nav aria-label="Conjuntos">
      <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {datasetList.map((c) => {
          const { years, bytes: total } = extension(c.arquivos);
          return (
            <li key={c.conjunto}>
              <a
                href={`#${c.conjunto}`}
                className="card group flex h-full flex-col gap-2 p-4 transition-colors hover:border-brand-400 dark:hover:border-brand-600"
              >
                <span className="flex items-start justify-between gap-3">
                  <span className="font-semibold group-hover:text-brand-800 dark:group-hover:text-brand-300">{c.titulo}</span>
                  <IconArrow className="mt-1 size-4 shrink-0 rotate-90 text-slate-400 group-hover:text-brand-600" />
                </span>
                <span className="muted line-clamp-2 text-sm">{c.descricao}</span>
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

interface BaseDatasetProps {
  dataset: Dataset;
  publicApi: string;
}

/** One dataset of the database: one card per year (download, verification and origin) and the data dictionary. */
export function BaseDataset({ dataset: c, publicApi }: BaseDatasetProps) {
  return (
    <Section id={c.conjunto} className="scroll-mt-24" title={c.titulo} description={c.descricao}>
      {c.observacoes.length > 0 && (
        <ul className="mb-4 space-y-1 rounded-lg border-l-4 border-accent-300 bg-accent-50/70 py-2 pr-3 pl-4 text-sm dark:border-accent-700 dark:bg-accent-950/30">
          {c.observacoes.map((o) => (
            <li key={o}>{o}</li>
          ))}
        </ul>
      )}

      {c.arquivos.length === 0 ? (
        <p className="muted text-sm">Ainda sem arquivos.</p>
      ) : (
        <ul className="grid gap-3 [grid-template-columns:repeat(auto-fit,minmax(9.5rem,1fr))]" aria-label={`Arquivos de ${c.titulo} por ano`}>
          {c.arquivos.map((a) => (
            <li
              key={a.ano}
              className="flex flex-col gap-3 rounded-lg border border-slate-200 bg-white/60 p-3 dark:border-slate-700 dark:bg-slate-900/40"
            >
              <div className="flex items-baseline justify-between gap-2">
                <span className="text-xl font-semibold tracking-tight tabular-nums">{a.ano}</span>
                <span className="muted text-xs tabular-nums">{bytes(a.bytes)}</span>
              </div>
              <div className="muted -mt-2 text-xs tabular-nums">
                {number(a.linhas)} linhas · {instant(a.geradaEm).slice(0, 10)}
              </div>
              <a href={`${publicApi}${a.url}`} className="btn-primary w-full" download>
                <IconDownload /> Baixar CSV
              </a>
              <details className="group text-xs">
                <summary className="muted flex cursor-pointer list-none items-center gap-1 hover:text-slate-900 dark:hover:text-slate-100 [&::-webkit-details-marker]:hidden">
                  <IconChevron className="size-3 -rotate-90 transition-transform group-open:rotate-0" /> Verificação e origem
                </summary>
                <div className="mt-2 space-y-2">
                  <div>
                    <div className="muted">SHA-256</div>
                    <code className="block font-mono break-all text-[0.6875rem] leading-snug">{a.sha256}</code>
                    <CopyText value={a.sha256} text="Copiar" copied="Copiado" className="link mt-0.5 inline-flex items-center gap-1" />
                  </div>
                  {a.origens.length > 0 && (
                    <div>
                      <div className="muted">Arquivos da Câmara</div>
                      <ul className="mt-0.5 space-y-0.5">
                        {a.origens.map((o) => {
                          const url = externalLink(o.origem);
                          return (
                            <li key={o.cargaId} className="break-words">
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
                            </li>
                          );
                        })}
                      </ul>
                    </div>
                  )}
                </div>
              </details>
            </li>
          ))}
        </ul>
      )}

      <details className="group mt-4 rounded-lg border border-slate-200 dark:border-slate-700">
        <summary className="flex cursor-pointer list-none items-center justify-between gap-2 px-3 py-2.5 text-sm font-medium [&::-webkit-details-marker]:hidden">
          <span>
            Dicionário de dados <span className="muted font-normal">· {c.campos.length} colunas</span>
          </span>
          <IconChevron className="size-4 text-slate-400 transition-transform group-open:rotate-180" />
        </summary>
        <div
          className="overflow-x-auto border-t border-slate-200 dark:border-slate-700"
          tabIndex={0}
          role="region"
          aria-label="Tabela com rolagem lateral"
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
            <IconDocument className="size-3.5" /> datapackage.json
          </a>{" "}
          · o mesmo dicionário em formato legível por máquina (Frictionless Data Package)
        </p>
      </details>
    </Section>
  );
}

interface StructuredDataProps {
  catalog: DataCatalog;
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
        description: `${c.descricao} ${c.observacoes.join(" ")}`.slice(0, 5000),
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
          name: `${c.conjunto}-${a.ano}.csv.gz`,
          encodingFormat: "text/csv",
          contentUrl: `${publicApi}${a.url}`,
          contentSize: bytes(a.bytes),
        })),
      };
    });
  if (datasets.length === 0) return null;

  return <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(datasets).replace(/</g, "\\u003c") }} />;
}
