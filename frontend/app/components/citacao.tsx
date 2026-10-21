import { useLocation, useRouteLoaderData, useSearchParams } from "react-router";
import type { loader as rootLoader } from "~/root";
import { abnt, apa, bibtex, chaveBibtex, selecionarCargas, type Citacao } from "~/lib/citacao";
import { baixarArquivo } from "~/lib/csv";
import { instante } from "~/lib/formato";
import { linkPermanente, type Efetivos } from "~/lib/link-permanente";
import { nomeRecurso } from "~/lib/recursos";
import { linkExterno } from "~/lib/url";
import { IconeBaixar } from "./icones";
import { CopiarTexto } from "./ui";

/**
 * "Como citar esta página": link permanente, citação em ABNT, APA e BibTeX e os arquivos da Câmara de que os
 * dados vieram, com data da carga e SHA-256. Em <details>: funciona sem JavaScript (o texto pode ser
 * selecionado); com JavaScript, há botões de copiar e de baixar o .bib.
 *
 * @param titulo    O mesmo título da página (MetaPagina), sem o nome do site.
 * @param recursos  Conjuntos da Câmara que a página usa (ver FONTES em lib/citacao).
 * @param anos      Anos dos conjuntos anuais; sem ele, todos os anos carregados.
 * @param efetivos  Valores que a página usou no lugar dos parâmetros ausentes (ver lib/link-permanente).
 */
export function ComoCitar({
  titulo,
  recursos,
  anos,
  efetivos,
}: {
  titulo: string;
  recursos: readonly string[];
  anos?: readonly number[];
  efetivos?: Efetivos;
}) {
  const raiz = useRouteLoaderData<typeof rootLoader>("root");
  const { pathname } = useLocation();
  const [parametros] = useSearchParams();
  if (!raiz?.siteUrl) return null;

  const citacao: Citacao = {
    titulo,
    link: linkPermanente(raiz.siteUrl, pathname, parametros, efetivos),
    acessoEm: raiz.hoje,
    cargas: selecionarCargas(raiz.fontes, recursos, anos),
  };
  const formatos = [
    { nome: "ABNT", texto: abnt(citacao) },
    { nome: "APA", texto: apa(citacao) },
    { nome: "BibTeX", texto: bibtex(citacao) },
  ];

  return (
    <details className="cartao mt-8 p-4 text-sm">
      <summary className="cursor-pointer font-semibold">Como citar esta página</summary>
      <div className="mt-4 space-y-5">
        <div>
          <h3 className="font-medium">Link permanente</h3>
          <p className="suave mt-0.5 text-xs">Com os filtros e os valores padrão desta consulta, para mostrar o mesmo recorte depois.</p>
          <div className="mt-1.5 flex flex-wrap items-center gap-2">
            <code className="min-w-0 rounded bg-slate-100 px-2 py-1 break-all dark:bg-slate-800">{citacao.link}</code>
            <CopiarTexto valor={citacao.link} texto="Copiar" copiado="Copiado" className="botao text-xs" />
          </div>
        </div>

        {formatos.map((f) => (
          <div key={f.nome}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="font-medium">{f.nome}</h3>
              <div className="flex gap-2">
                <CopiarTexto valor={f.texto} texto="Copiar" copiado="Copiado" className="botao text-xs" />
                {f.nome === "BibTeX" && (
                  <button
                    type="button"
                    className="botao text-xs"
                    onClick={() => baixarArquivo(`${chaveBibtex(citacao.link)}.bib`, f.texto + "\n", "application/x-bibtex;charset=utf-8")}
                  >
                    <IconeBaixar /> Baixar .bib
                  </button>
                )}
              </div>
            </div>
            <pre className="mt-1.5 rounded bg-slate-100 p-3 text-xs whitespace-pre-wrap break-words dark:bg-slate-800">{f.texto}</pre>
          </div>
        ))}

        <div>
          <h3 className="font-medium">Origem dos dados</h3>
          {citacao.cargas.length === 0 ? (
            <p className="suave mt-1">A situação das cargas está indisponível agora.</p>
          ) : (
            <div className="mt-1.5 overflow-x-auto">
              <table className="w-full text-xs">
                <thead>
                  <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
                    <th scope="col" className="py-1.5 pr-3 font-medium">Conjunto</th>
                    <th scope="col" className="py-1.5 pr-3 font-medium">Ano</th>
                    <th scope="col" className="py-1.5 pr-3 font-medium">Carga</th>
                    <th scope="col" className="py-1.5 font-medium">Arquivo da Câmara e SHA-256</th>
                  </tr>
                </thead>
                <tbody>
                  {citacao.cargas.map((c) => {
                    const url = linkExterno(c.origem);
                    return (
                      <tr key={`${c.recurso}-${c.ano}`} className="border-b border-slate-100 align-top last:border-0 dark:border-slate-800/70">
                        <td className="py-1.5 pr-3">{nomeRecurso(c.recurso)}</td>
                        <td className="py-1.5 pr-3 tabular-nums">{c.ano ?? "cadastro"}</td>
                        <td className="py-1.5 pr-3 tabular-nums whitespace-nowrap">{instante(c.concluidaEm)}</td>
                        <td className="py-1.5 break-all">
                          {url ? (
                            <a href={url} className="link" rel="noreferrer">
                              {url.split("/").at(-1)}
                            </a>
                          ) : (
                            "API da Câmara"
                          )}
                          {c.sha256 && <code className="suave mt-0.5 block">{c.sha256}</code>}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
          <p className="suave mt-2 text-xs">
            O NexoPúblico guarda só a versão mais recente de cada conjunto. Se a Câmara corrigir um dado, esta página passa a mostrar o valor
            corrigido, e o hash acima muda. Para reproduzir um resultado, guarde o hash e baixe o arquivo da Câmara.
          </p>
        </div>
      </div>
    </details>
  );
}
