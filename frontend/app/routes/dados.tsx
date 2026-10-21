import { useRouteLoaderData } from "react-router";
import type { Route } from "./+types/dados";
import type { loader as rootLoader } from "~/root";
import { ComoCitar } from "~/components/citacao";
import { MetaPagina } from "~/components/compartilhamento";
import { ConjuntoBase, DadosEstruturados } from "~/components/dados";
import { Secao, TituloPagina } from "~/components/ui";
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
        descricao="Os dados que o site usa, em arquivos completos: um por conjunto e ano, com dicionário de dados, hash de verificação e os arquivos da Câmara de que vieram."
      />

      <div className="space-y-6">
        <Secao titulo="Formato, licença e verificação">
          <div className="grid gap-6 text-sm leading-relaxed md:grid-cols-2">
            <ul className="list-disc space-y-1 pl-5">
              <li>CSV com cabeçalho, UTF-8 sem BOM, separador vírgula e ponto decimal; comprimido com gzip (.csv.gz).</li>
              <li>Datas no formato AAAA-MM-DD; valores em reais com duas casas; campo vazio indica valor ausente.</li>
              <li>
                Cada arquivo é gerado ao fim da carga que muda os dados dele. O hash SHA-256 é o do arquivo comprimido: confira com{" "}
                <code>sha256sum</code> depois de baixar.
              </li>
              <li>Até 30 downloads novos por endereço IP por hora; continuar um download interrompido não conta.</li>
            </ul>
            <ul className="list-disc space-y-1 pl-5">
              <li>
                Licença{" "}
                <a href={catalogo.licenca.url} className="link" rel="noreferrer">
                  CC BY 4.0
                </a>
                : reuso livre, com atribuição ao NexoPúblico e à Câmara dos Deputados como fonte.
              </li>
              <li>
                Os dados de origem são os{" "}
                <a href={catalogo.fonte} className="link" rel="noreferrer">
                  Dados Abertos da Câmara dos Deputados
                </a>
                ; as métricas seguem a metodologia descrita em Sobre o projeto.
              </li>
              <li>
                Leitura em Python: <code>pandas.read_csv(url)</code>; em R: <code>read.csv(gzcon(url(endereco)))</code>.
              </li>
              <li>
                Catálogo legível por máquina:{" "}
                <a href={`${apiPublica}/api/dados`} className="link">
                  /api/dados
                </a>
                .
              </li>
            </ul>
          </div>
        </Secao>

        {catalogo.conjuntos.map((c) => (
          <ConjuntoBase key={c.conjunto} conjunto={c} apiPublica={apiPublica} />
        ))}
      </div>

      <ComoCitar titulo="Base para download do NexoPúblico" recursos={TODAS_AS_FONTES} />
    </>
  );
}
