import { useRouteLoaderData } from "react-router";
import type { Route } from "./+types/dados";
import type { loader as rootLoader } from "~/root";
import { HowToCite } from "~/components/citacao";
import { PageMeta } from "~/components/compartilhamento";
import { BaseDataset, StructuredData, DatasetIndex, BaseSummary } from "~/components/dados";
import { PageTitle } from "~/components/ui";
import { SOURCES } from "~/lib/citacao";
import { dataCatalog } from "~/server/dados.server";

export async function loader() {
  return { catalogo: await dataCatalog() };
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";

const ALL_SOURCES = Object.values(SOURCES).flat();

export default function Data({ loaderData }: Route.ComponentProps) {
  const { catalogo: catalog } = loaderData;
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const publicApi = root?.apiPublica ?? "";

  return (
    <>
      <PageMeta
        titulo="Base para download"
        descricao="Conjuntos completos em CSV, um arquivo por ano, com dicionário de dados, hash SHA-256 e as cargas da Câmara de origem. Licença CC BY 4.0."
      />
      {root?.siteUrl && <StructuredData catalogo={catalog} siteUrl={root.siteUrl} apiPublica={publicApi} />}
      <PageTitle
        sobretitulo="Dados abertos"
        titulo="Base para download"
        descricao="Os dados do site em arquivos completos, um por conjunto e ano, com dicionário de dados e os arquivos da Câmara de origem."
      />

      <div className="space-y-6">
        <BaseSummary catalogo={catalog} />
        <DatasetIndex conjuntos={catalog.conjuntos} />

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
              <a href={`${publicApi}/api/dados`} className="link">
                /api/dados
              </a>
            </p>
          </div>
          <div className="cartao p-6">
            <h2 className="font-semibold">Licença e fonte</h2>
            <p className="mt-3 text-sm leading-relaxed">
              <a href={catalog.licenca.url} className="chip mr-1 font-semibold" rel="noreferrer">
                CC BY 4.0
              </a>{" "}
              Reuso livre, com atribuição ao NexoPúblico e à Câmara dos Deputados como fonte.
            </p>
            <p className="mt-3 text-sm leading-relaxed">
              Dados de origem:{" "}
              <a href={catalog.fonte} className="link" rel="noreferrer">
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

        {catalog.conjuntos.map((c) => (
          <BaseDataset key={c.conjunto} conjunto={c} apiPublica={publicApi} />
        ))}
      </div>

      <HowToCite titulo="Base para download do NexoPúblico" recursos={ALL_SOURCES} />
    </>
  );
}
