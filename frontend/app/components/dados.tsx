import { bytes, instante, numero } from "~/lib/formato";
import { nomeRecurso } from "~/lib/recursos";
import { linkExterno } from "~/lib/url";
import type { CatalogoDados, ConjuntoDados } from "~/types/dados";
import { IconeBaixar, IconeChevron, IconeDocumento, IconeSeta } from "./icones";
import { CopiarTexto, Secao } from "./ui";

/** Soma de bytes e intervalo de anos dos arquivos de um conjunto. */
function extensao(arquivos: { ano: number; bytes: number }[]) {
  const anos = arquivos.map((a) => a.ano);
  return {
    anos: anos.length ? (Math.min(...anos) === Math.max(...anos) ? `${anos[0]}` : `${Math.min(...anos)}–${Math.max(...anos)}`) : null,
    bytes: arquivos.reduce((s, a) => s + a.bytes, 0),
  };
}

/** Resumo da base: conjuntos, anos cobertos, arquivos e tamanho, licença. */
export function ResumoBase({ catalogo }: { catalogo: CatalogoDados }) {
  const arquivos = catalogo.conjuntos.flatMap((c) => c.arquivos);
  const { anos, bytes: total } = extensao(arquivos);
  const itens: [string, string, string?][] = [
    ["Conjuntos", numero(catalogo.conjuntos.length)],
    ["Anos", anos ?? "—"],
    ["Arquivos", numero(arquivos.length), bytes(total)],
    ["Licença", catalogo.licenca.nome.replace(/-/g, " ")],
  ];
  return (
    <dl className="cartao grid grid-cols-2 divide-slate-200 overflow-hidden lg:grid-cols-4 lg:divide-x dark:divide-slate-700">
      {itens.map(([rotulo, valor, detalhe]) => (
        <div key={rotulo} className="p-3 sm:p-6">
          <dt className="rotulo">{rotulo}</dt>
          <dd className="mt-1 flex items-baseline gap-2">
            <span className="text-2xl font-semibold tracking-tight tabular-nums">{valor}</span>
            {detalhe && <span className="suave text-sm tabular-nums">{detalhe}</span>}
          </dd>
        </div>
      ))}
    </dl>
  );
}

/** Índice dos conjuntos: um cartão por conjunto, com âncora para a seção dele. */
export function IndiceConjuntos({ conjuntos }: { conjuntos: ConjuntoDados[] }) {
  return (
    <nav aria-label="Conjuntos">
      <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {conjuntos.map((c) => {
          const { anos, bytes: total } = extensao(c.arquivos);
          return (
            <li key={c.conjunto}>
              <a
                href={`#${c.conjunto}`}
                className="cartao group flex h-full flex-col gap-2 p-4 transition-colors hover:border-marca-400 dark:hover:border-marca-600"
              >
                <span className="flex items-start justify-between gap-3">
                  <span className="font-semibold group-hover:text-marca-800 dark:group-hover:text-marca-300">{c.titulo}</span>
                  <IconeSeta className="mt-1 size-4 shrink-0 rotate-90 text-slate-400 group-hover:text-marca-600" />
                </span>
                <span className="suave line-clamp-2 text-sm">{c.descricao}</span>
                <span className="mt-auto flex flex-wrap gap-1.5 pt-1">
                  {anos && <span className="chip tabular-nums">{anos}</span>}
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

/** Um conjunto da base: um cartão por ano (baixar, verificação e origem) e o dicionário de dados. */
export function ConjuntoBase({ conjunto: c, apiPublica }: { conjunto: ConjuntoDados; apiPublica: string }) {
  return (
    <Secao
      id={c.conjunto}
      className="scroll-mt-24"
      titulo={c.titulo}
      descricao={c.descricao}
    >
      {c.observacoes.length > 0 && (
        <ul className="mb-4 space-y-1 rounded-lg border-l-4 border-destaque-300 bg-destaque-50/70 py-2 pr-3 pl-4 text-sm dark:border-destaque-700 dark:bg-destaque-950/30">
          {c.observacoes.map((o) => (
            <li key={o}>{o}</li>
          ))}
        </ul>
      )}

      {c.arquivos.length === 0 ? (
        <p className="suave text-sm">Ainda sem arquivos.</p>
      ) : (
        <ul className="grid gap-3 [grid-template-columns:repeat(auto-fit,minmax(9.5rem,1fr))]" aria-label={`Arquivos de ${c.titulo} por ano`}>
          {c.arquivos.map((a) => (
            <li key={a.ano} className="flex flex-col gap-3 rounded-lg border border-slate-200 bg-white/60 p-3 dark:border-slate-700 dark:bg-slate-900/40">
              <div className="flex items-baseline justify-between gap-2">
                <span className="text-xl font-semibold tracking-tight tabular-nums">{a.ano}</span>
                <span className="suave text-xs tabular-nums">{bytes(a.bytes)}</span>
              </div>
              <div className="suave -mt-2 text-xs tabular-nums">
                {numero(a.linhas)} linhas · {instante(a.geradaEm).slice(0, 10)}
              </div>
              <a href={`${apiPublica}${a.url}`} className="botao-primario w-full" download>
                <IconeBaixar /> Baixar CSV
              </a>
              <details className="group text-xs">
                <summary className="suave flex cursor-pointer list-none items-center gap-1 hover:text-slate-900 dark:hover:text-slate-100 [&::-webkit-details-marker]:hidden">
                  <IconeChevron className="size-3 -rotate-90 transition-transform group-open:rotate-0" /> Verificação e origem
                </summary>
                <div className="mt-2 space-y-2">
                  <div>
                    <div className="suave">SHA-256</div>
                    <code className="block font-mono break-all text-[0.6875rem] leading-snug">{a.sha256}</code>
                    <CopiarTexto valor={a.sha256} texto="Copiar" copiado="Copiado" className="link mt-0.5 inline-flex items-center gap-1" />
                  </div>
                  {a.origens.length > 0 && (
                    <div>
                      <div className="suave">Arquivos da Câmara</div>
                      <ul className="mt-0.5 space-y-0.5">
                        {a.origens.map((o) => {
                          const url = linkExterno(o.origem);
                          return (
                            <li key={o.cargaId} className="break-words">
                              {url ? (
                                <a href={url} className="link" rel="noreferrer">
                                  {url.split("/").at(-1)}
                                </a>
                              ) : (
                                <>
                                  {nomeRecurso(o.recurso)}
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
            Dicionário de dados <span className="suave font-normal">· {c.campos.length} colunas</span>
          </span>
          <IconeChevron className="size-4 text-slate-400 transition-transform group-open:rotate-180" />
        </summary>
        <div className="overflow-x-auto border-t border-slate-200 dark:border-slate-700">
          <table className="w-full text-sm">
            <thead>
              <tr className="suave bg-slate-50 text-left dark:bg-slate-900/60">
                <th scope="col" className="px-3 py-2 font-medium">Coluna</th>
                <th scope="col" className="px-3 py-2 font-medium">Tipo</th>
                <th scope="col" className="px-3 py-2 font-medium">Descrição</th>
              </tr>
            </thead>
            <tbody>
              {c.campos.map((campo) => (
                <tr key={campo.nome} className="border-t border-slate-200 align-top dark:border-slate-700">
                  <td className="px-3 py-2 whitespace-nowrap">
                    <code className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-xs dark:bg-slate-800">{campo.nome}</code>
                  </td>
                  <td className="suave px-3 py-2 font-mono text-xs">{campo.tipo}</td>
                  <td className="px-3 py-2">{campo.descricao}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="suave border-t border-slate-200 px-3 py-2.5 text-xs dark:border-slate-700">
          <a href={`${apiPublica}${c.dicionario}`} className="link inline-flex items-center gap-1">
            <IconeDocumento className="size-3.5" /> datapackage.json
          </a>{" "}
          · o mesmo dicionário em formato legível por máquina (Frictionless Data Package)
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
