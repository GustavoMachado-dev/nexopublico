import { useRouteLoaderData } from "react-router";
import type { Route } from "./+types/dados";
import type { loader as rootLoader } from "~/root";
import { ComoCitar } from "~/components/citacao";
import { MetaPagina } from "~/components/compartilhamento";
import { ConjuntoBase, DadosEstruturados, IndiceConjuntos, ResumoBase } from "~/components/dados";
import { TituloPagina } from "~/components/ui";
import { FONTES } from "~/lib/citacao";
import { catalogoDados } from "~/server/dados.server";

export async function loader() {
  return { catalogo: await catalogoDados() };
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";

const TODAS_AS_FONTES = Object.values(FONTES).flat();

export default function Dados({ loaderData }: Route.ComponentProps) {
  const { catalogo } = loaderData;
  const raiz = useRouteLoaderData<typeof rootLoader>("root");
  const apiPublica = raiz?.apiPublica ?? "";

  return (
    <>
      <MetaPagina
        titulo="Base para download"
        descricao="Conjuntos completos em CSV, um arquivo por ano, com dicionário de dados, hash SHA-256 e as cargas da Câmara de origem. Licença CC BY 4.0."
      />
      {raiz?.siteUrl && <DadosEstruturados catalogo={catalogo} siteUrl={raiz.siteUrl} apiPublica={apiPublica} />}
      <TituloPagina
        sobretitulo="Dados abertos"
        titulo="Base para download"
        descricao="Os dados do site em arquivos completos, um por conjunto e ano, com dicionário de dados e os arquivos da Câmara de origem."
      />

      <div className="space-y-6">
        <ResumoBase catalogo={catalogo} />
        <IndiceConjuntos conjuntos={catalogo.conjuntos} />

        <section className="grid gap-6 lg:grid-cols-3" aria-label="Como usar">
          <div className="cartao p-6">
            <h2 className="font-semibold">Formato</h2>
            <ul className="mt-3 space-y-2 text-sm leading-relaxed">
              <li>CSV com cabeçalho, UTF-8, separador vírgula e ponto decimal, comprimido em gzip.</li>
              <li>Datas em AAAA-MM-DD; valores em reais com duas casas.</li>
              <li>Campo vazio indica valor ausente.</li>
            </ul>
          </div>
          <div className="cartao p-6">
            <h2 className="font-semibold">Leitura</h2>
            <pre className="mt-3 overflow-x-auto rounded-lg bg-slate-900 p-3 font-mono text-xs leading-relaxed text-slate-100 dark:bg-slate-950">
              <span className="text-slate-400"># Python</span>
              {"\n"}pandas.read_csv(url)
              {"\n\n"}
              <span className="text-slate-400"># R</span>
              {"\n"}read.csv(gzcon(url(endereco)))
              {"\n\n"}
              <span className="text-slate-400"># Conferir o arquivo baixado</span>
              {"\n"}sha256sum arquivo.csv.gz
            </pre>
            <p className="suave mt-3 text-sm">
              Catálogo legível por máquina:{" "}
              <a href={`${apiPublica}/api/dados`} className="link">
                /api/dados
              </a>
            </p>
          </div>
          <div className="cartao p-6">
            <h2 className="font-semibold">Licença e fonte</h2>
            <p className="mt-3 text-sm leading-relaxed">
              <a href={catalogo.licenca.url} className="chip mr-1 font-semibold" rel="noreferrer">
                CC BY 4.0
              </a>{" "}
              Reuso livre, com atribuição ao NexoPúblico e à Câmara dos Deputados como fonte.
            </p>
            <p className="mt-3 text-sm leading-relaxed">
              Dados de origem:{" "}
              <a href={catalogo.fonte} className="link" rel="noreferrer">
                Dados Abertos da Câmara dos Deputados
              </a>
              . Métricas calculadas conforme a{" "}
              <a href="/sobre#metodologia" className="link">
                metodologia
              </a>
              .
            </p>
          </div>
        </section>

        {catalogo.conjuntos.map((c) => (
          <ConjuntoBase key={c.conjunto} conjunto={c} apiPublica={apiPublica} />
        ))}
      </div>

      <ComoCitar titulo="Base para download do NexoPúblico" recursos={TODAS_AS_FONTES} />
    </>
  );
}
