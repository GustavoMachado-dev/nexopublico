import { useLocation, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";

const SITE = "NexoPúblico";

/**
 * Metadados da página no <head> (o React 19 os move para lá): título, descrição, endereço canônico e
 * indexação. Toda página usa este componente em vez de escrever <title> e <meta> soltos.
 *
 * O canônico é o caminho sem parâmetros: o robots.txt exclui dos buscadores as URLs com parâmetros, e um
 * canônico com eles apontaria para uma URL que não é rastreada. Sem NEXO_SITE_URL, o canônico fica de fora.
 *
 * @param titulo    Sem o nome do site, que é acrescentado ("… — NexoPúblico"), a não ser com `semSufixo`.
 * @param indexar   false em páginas que não devem aparecer em buscadores (busca, erros, espera da Câmara).
 */
export function MetaPagina({
  titulo,
  descricao,
  indexar = true,
  semSufixo = false,
}: {
  titulo: string;
  descricao?: string | null;
  indexar?: boolean;
  semSufixo?: boolean;
}) {
  const siteUrl = useRouteLoaderData<typeof rootLoader>("root")?.siteUrl;
  const { pathname } = useLocation();
  return (
    <>
      <title>{semSufixo ? titulo : `${titulo} — ${SITE}`}</title>
      {descricao && <meta name="description" content={descricao} />}
      {indexar ? siteUrl && <link rel="canonical" href={siteUrl + pathname} /> : <meta name="robots" content="noindex" />}
    </>
  );
}
