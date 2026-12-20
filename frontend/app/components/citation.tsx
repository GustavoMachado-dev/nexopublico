/**
 * "Como citar esta página" (how to cite this page): permalink, ABNT, APA and BibTeX citations and the Chamber files
 * the page's data came from.
 *
 * @module ~/components/citation
 * @layer presentation
 */
import { useLocation, useRouteLoaderData, useSearchParams } from "react-router";
import type { loader as rootLoader } from "~/root";
import { abnt, apa, bibtex, bibtexKey, selectLoads, type Citation } from "~/lib/citation";
import { downloadFile } from "~/lib/csv";
import { instant } from "~/lib/format";
import { permalink, type Effective } from "~/lib/permalink";
import { resourceName } from "~/lib/resources";
import { externalLink } from "~/lib/url";
import { IconDownload } from "./icons";
import { CopyText } from "./ui";

interface HowToCiteProps {
  title: string;
  resources: readonly string[];
  years?: readonly number[];
  effective?: Effective;
}

/**
 * "Como citar esta página" (how to cite this page): permalink, ABNT, APA and BibTeX citations and the Chamber
 * files the data came from, with data load date and SHA-256. Inside <details>: works without JavaScript (the
 * text can be selected); with JavaScript, there are buttons to copy and to download the .bib file.
 *
 * @param title - The same page title as in PageMeta, without the site name.
 * @param resources - Chamber datasets the page uses (see SOURCES in lib/citation).
 * @param years - Years of the annual datasets; without it, all loaded years.
 * @param effective - Values the page used in place of missing parameters (see lib/permalink).
 */
export function HowToCite({ title, resources, years, effective }: HowToCiteProps) {
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const { pathname } = useLocation();
  const [parameters] = useSearchParams();
  if (!root?.siteUrl) return null;

  const citation: Citation = {
    title,
    link: permalink(root.siteUrl, pathname, parameters, effective),
    accessedAt: root.today,
    loads: selectLoads(root.sources, resources, years),
  };
  const formats = [
    { name: "ABNT", text: abnt(citation) },
    { name: "APA", text: apa(citation) },
    { name: "BibTeX", text: bibtex(citation) },
  ];

  return (
    <details className="card mt-8 p-4 text-sm">
      <summary className="cursor-pointer font-semibold">Como citar esta página</summary>
      <div className="mt-4 space-y-5">
        <div>
          <h3 className="font-medium">Link permanente</h3>
          <p className="muted mt-0.5 text-xs">Com os filtros e os valores padrão desta consulta, para mostrar o mesmo recorte depois.</p>
          <div className="mt-1.5 flex flex-wrap items-center gap-2">
            <code className="min-w-0 rounded bg-slate-100 px-2 py-1 break-all dark:bg-slate-800">{citation.link}</code>
            <CopyText value={citation.link} text="Copiar" label="Copiar link permanente" copied="Copiado" className="btn text-xs" />
          </div>
        </div>

        {formats.map((f) => (
          <div key={f.name}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="font-medium">{f.name}</h3>
              <div className="flex gap-2">
                <CopyText value={f.text} text="Copiar" label={`Copiar citação ${f.name}`} copied="Copiado" className="btn text-xs" />
                {f.name === "BibTeX" && (
                  <button
                    type="button"
                    className="btn text-xs"
                    onClick={() => downloadFile(`${bibtexKey(citation.link)}.bib`, f.text + "\n", "application/x-bibtex;charset=utf-8")}
                  >
                    <IconDownload /> Baixar .bib
                  </button>
                )}
              </div>
            </div>
            <pre className="mt-1.5 rounded bg-slate-100 p-3 text-xs whitespace-pre-wrap break-words dark:bg-slate-800">{f.text}</pre>
          </div>
        ))}

        <div>
          <h3 className="font-medium">Origem dos dados</h3>
          {citation.loads.length === 0 ? (
            <p className="muted mt-1">A situação das cargas está indisponível agora.</p>
          ) : (
            <div className="mt-1.5 overflow-x-auto" role="region" tabIndex={0} aria-label="Origem dos dados, tabela com rolagem lateral">
              <table className="w-full text-xs">
                <thead>
                  <tr className="muted border-b border-slate-200 text-left dark:border-slate-700">
                    <th scope="col" className="py-1.5 pr-3 font-medium">
                      Conjunto
                    </th>
                    <th scope="col" className="py-1.5 pr-3 font-medium">
                      Ano
                    </th>
                    <th scope="col" className="py-1.5 pr-3 font-medium">
                      Carga
                    </th>
                    <th scope="col" className="py-1.5 font-medium">
                      Arquivo da Câmara e SHA-256
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {citation.loads.map((c) => {
                    const url = externalLink(c.origem);
                    return (
                      <tr key={`${c.recurso}-${c.ano}`} className="border-b border-slate-200 align-top last:border-0 dark:border-slate-700">
                        <td className="py-1.5 pr-3">{resourceName(c.recurso)}</td>
                        <td className="py-1.5 pr-3 tabular-nums">{c.ano ?? "cadastro"}</td>
                        <td className="py-1.5 pr-3 tabular-nums whitespace-nowrap">{instant(c.concluidaEm)}</td>
                        <td className="py-1.5 break-all">
                          {url ? (
                            <a href={url} className="link" rel="noreferrer">
                              {url.split("/").at(-1)}
                            </a>
                          ) : (
                            "API da Câmara"
                          )}
                          {c.sha256 && <code className="muted mt-0.5 block">{c.sha256}</code>}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
          <p className="muted mt-2 text-xs">
            O NexoPúblico guarda só a versão mais recente de cada conjunto. Se a Câmara corrigir um dado, esta página passa a mostrar o valor
            corrigido, e o hash acima muda. Para reproduzir um resultado, guarde o hash e baixe o arquivo da Câmara.
          </p>
        </div>
      </div>
    </details>
  );
}
