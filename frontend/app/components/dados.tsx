import { bytes, instante, numero } from "~/lib/formato";
import { nomeRecurso } from "~/lib/recursos";
import { linkExterno } from "~/lib/url";
import type { CatalogoDados, ConjuntoDados } from "~/types/dados";
import { IconeBaixar } from "./icones";
import { CopiarTexto, Secao } from "./ui";

/** Um conjunto da base: arquivos por ano (com hash e origem) e o dicionário de dados. */
export function ConjuntoBase({ conjunto: c, apiPublica }: { conjunto: ConjuntoDados; apiPublica: string }) {
  return (
    <Secao id={c.conjunto} titulo={c.titulo} descricao={c.descricao}>
      {c.observacoes.length > 0 && (
        <ul className="suave mb-4 list-disc space-y-1 pl-5 text-sm">
          {c.observacoes.map((o) => (
            <li key={o}>{o}</li>
          ))}
        </ul>
      )}

      {c.arquivos.length === 0 ? (
        <p className="suave text-sm">Nenhum arquivo gerado ainda: o conjunto é gerado ao fim da carga anual.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <caption className="sr-only">Arquivos de {c.titulo} por ano</caption>
            <thead>
              <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
                <th scope="col" className="py-2 pr-3 font-medium">Ano</th>
                <th scope="col" className="py-2 pr-3 text-right font-medium">Linhas</th>
                <th scope="col" className="py-2 pr-3 text-right font-medium">Tamanho</th>
                <th scope="col" className="py-2 pr-3 font-medium">Gerado em</th>
                <th scope="col" className="py-2 pr-3 font-medium">SHA-256 do arquivo</th>
                <th scope="col" className="py-2 font-medium"><span className="sr-only">Baixar</span></th>
              </tr>
            </thead>
            <tbody>
              {c.arquivos.map((a) => (
                <tr key={a.ano} className="border-b border-slate-100 align-top last:border-0 dark:border-slate-800/70">
                  <th scope="row" className="py-2 pr-3 text-left font-medium tabular-nums">{a.ano}</th>
                  <td className="py-2 pr-3 text-right tabular-nums">{numero(a.linhas)}</td>
                  <td className="py-2 pr-3 text-right tabular-nums whitespace-nowrap">{bytes(a.bytes)}</td>
                  <td className="py-2 pr-3 tabular-nums whitespace-nowrap">{instante(a.geradaEm)}</td>
                  <td className="py-2 pr-3">
                    <code className="suave block max-w-[16rem] truncate text-xs" title={a.sha256}>
                      {a.sha256}
                    </code>
                    <CopiarTexto valor={a.sha256} texto="Copiar hash" copiado="Copiado" className="link mt-0.5 inline-flex items-center gap-1 text-xs" />
                    {a.origens.length > 0 && (
                      <details className="mt-1 text-xs">
                        <summary className="cursor-pointer">Arquivos da Câmara de origem</summary>
                        <ul className="mt-1 space-y-1">
                          {a.origens.map((o) => {
                            const url = linkExterno(o.origem);
                            return (
                              <li key={o.cargaId}>
                                {nomeRecurso(o.recurso)}
                                {o.ano != null && ` ${o.ano}`}: {url ? <a href={url} className="link" rel="noreferrer">{url.split("/").at(-1)}</a> : "API da Câmara"}
                                , carga de {instante(o.concluidaEm)}
                                {o.sha256 && <code className="suave block break-all">{o.sha256}</code>}
                              </li>
                            );
                          })}
                        </ul>
                      </details>
                    )}
                  </td>
                  <td className="py-2">
                    <a href={`${apiPublica}${a.url}`} className="botao text-xs whitespace-nowrap" download>
                      <IconeBaixar /> .csv.gz
                    </a>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <details className="mt-4 text-sm">
        <summary className="cursor-pointer font-medium">Dicionário de dados ({c.campos.length} colunas)</summary>
        <div className="mt-2 overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
                <th scope="col" className="py-1.5 pr-3 font-medium">Coluna</th>
                <th scope="col" className="py-1.5 pr-3 font-medium">Tipo</th>
                <th scope="col" className="py-1.5 font-medium">Descrição</th>
              </tr>
            </thead>
            <tbody>
              {c.campos.map((campo) => (
                <tr key={campo.nome} className="border-b border-slate-100 align-top last:border-0 dark:border-slate-800/70">
                  <td className="py-1.5 pr-3"><code>{campo.nome}</code></td>
                  <td className="suave py-1.5 pr-3">{campo.tipo}</td>
                  <td className="py-1.5">{campo.descricao}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="suave mt-2 text-xs">
          O mesmo dicionário, legível por máquina:{" "}
          <a href={`${apiPublica}${c.dicionario}`} className="link">
            datapackage.json
          </a>{" "}
          (Frictionless Data Package).
        </p>
      </details>
    </Secao>
  );
}

/**
 * Marcação schema.org/Dataset de cada conjunto, lida por buscadores de dados (Google Dataset Search). O JSON vai
 * num <script>; "<" é escapado para que nenhum texto feche a tag.
 */
export function DadosEstruturados({ catalogo, siteUrl, apiPublica }: { catalogo: CatalogoDados; siteUrl: string; apiPublica: string }) {
  const datasets = catalogo.conjuntos
    .filter((c) => c.arquivos.length > 0)
    .map((c) => {
      const anos = c.arquivos.map((a) => a.ano);
      return {
        "@context": "https://schema.org",
        "@type": "Dataset",
        name: `${c.titulo} — NexoPúblico`,
        description: `${c.descricao} ${c.observacoes.join(" ")}`.slice(0, 5000),
        url: `${siteUrl}/dados#${c.conjunto}`,
        license: catalogo.licenca.url,
        isAccessibleForFree: true,
        creator: { "@type": "Organization", name: "NexoPúblico", url: siteUrl },
        isBasedOn: catalogo.fonte,
        inLanguage: "pt-BR",
        spatialCoverage: { "@type": "Place", name: "Brasil" },
        temporalCoverage: `${Math.min(...anos)}/${Math.max(...anos)}`,
        dateModified: c.arquivos.map((a) => a.geradaEm).sort().at(-1),
        variableMeasured: c.campos.map((campo) => campo.nome),
        distribution: c.arquivos.map((a) => ({
          "@type": "DataDownload",
          name: `${c.conjunto}-${a.ano}.csv.gz`,
          encodingFormat: "text/csv",
          contentUrl: `${apiPublica}${a.url}`,
          contentSize: bytes(a.bytes),
        })),
      };
    });
  if (datasets.length === 0) return null;
  return <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(datasets).replace(/</g, "\\u003c") }} />;
}
