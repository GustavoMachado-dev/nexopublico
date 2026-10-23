import { useLocation, useRouteLoaderData } from "react-router";
import { IconeFeed } from "./icones";
import type { loader as rootLoader } from "~/root";
import { SECOES, textoAlternativo, type Previa } from "~/lib/compartilhamento";

const SITE = "NexoPúblico";

/** Imagem de prévia (/imagens/:tipo/:id.png), com os parâmetros que definem o conteúdo e o texto alternativo. */
export type ImagemPrevia = { caminho: string; parametros?: Record<string, string | number | null | undefined>; alt: string };

/** Imagem de prévia de um item, a partir da mesma Previa que gera a imagem no servidor. */
export function imagemPrevia(tipo: string, id: string | number, previa: Previa, parametros?: ImagemPrevia["parametros"]): ImagemPrevia {
  return { caminho: `/imagens/${tipo}/${id}.png`, parametros, alt: textoAlternativo(previa) };
}

/** Imagem da seção do caminho (primeiro segmento; "/" é o início), para páginas sem imagem própria. */
function imagemDaSecao(pathname: string): ImagemPrevia | null {
  const secao = pathname.split("/")[1] || "inicio";
  const s = SECOES[secao];
  return s ? { caminho: `/imagens/secao/${secao}.png`, alt: `${s.titulo}. ${s.texto}` } : null;
}

/**
 * Metadados da página no <head> (o React 19 os move para lá): título, descrição, endereço canônico, indexação
 * e a prévia de compartilhamento (Open Graph e cartão do X). Toda página usa este componente em vez de escrever
 * <title> e <meta> soltos.
 *
 * O canônico e og:url são o caminho sem parâmetros: o robots.txt exclui dos buscadores as URLs com parâmetros.
 * A imagem leva os parâmetros que definem o conteúdo (ex.: a legislatura). Sem NEXO_SITE_URL, ficam de fora o
 * canônico e a prévia, que exigem endereços absolutos.
 *
 * @param titulo  Sem o nome do site, que é acrescentado ("… — NexoPúblico"), a não ser com `semSufixo`.
 * @param indexar false em páginas que não devem aparecer em buscadores nem ter prévia (busca, erros, espera).
 * @param imagem  Imagem própria da página; sem ela, a da seção do caminho.
 * @param feed    Feed Atom da página, anunciado aos leitores de feed (link rel="alternate").
 */
export function MetaPagina({
  titulo,
  descricao,
  indexar = true,
  semSufixo = false,
  imagem,
  feed,
}: {
  titulo: string;
  descricao?: string | null;
  indexar?: boolean;
  semSufixo?: boolean;
  imagem?: ImagemPrevia;
  feed?: { caminho: string; titulo: string };
}) {
  const siteUrl = useRouteLoaderData<typeof rootLoader>("root")?.siteUrl;
  const { pathname } = useLocation();
  const tituloCompleto = semSufixo ? titulo : `${titulo} — ${SITE}`;
  if (!indexar) {
    return (
      <>
        <title>{tituloCompleto}</title>
        <meta name="robots" content="noindex" />
      </>
    );
  }

  const canonico = siteUrl ? siteUrl + pathname : null;
  const previa = imagem ?? imagemDaSecao(pathname);
  const descricaoPrevia = descricao ?? (previa ? previa.alt : null);
  let urlImagem: string | null = null;
  if (siteUrl && previa) {
    const query = new URLSearchParams();
    for (const [chave, valor] of Object.entries(previa.parametros ?? {})) if (valor != null && valor !== "") query.set(chave, String(valor));
    urlImagem = `${siteUrl}${previa.caminho}${query.size ? `?${query}` : ""}`;
  }

  return (
    <>
      <title>{tituloCompleto}</title>
      {descricao && <meta name="description" content={descricao} />}
      {canonico && <link rel="canonical" href={canonico} />}
      {siteUrl && feed && <link rel="alternate" type="application/atom+xml" title={feed.titulo} href={siteUrl + feed.caminho} />}
      {canonico && (
        <>
          <meta property="og:site_name" content={SITE} />
          <meta property="og:locale" content="pt_BR" />
          <meta property="og:type" content="website" />
          <meta property="og:title" content={titulo} />
          {descricaoPrevia && <meta property="og:description" content={descricaoPrevia} />}
          <meta property="og:url" content={canonico} />
        </>
      )}
      {urlImagem && previa && (
        <>
          <meta property="og:image" content={urlImagem} />
          <meta property="og:image:type" content="image/png" />
          <meta property="og:image:width" content="1200" />
          <meta property="og:image:height" content="630" />
          <meta property="og:image:alt" content={previa.alt} />
          <meta name="twitter:card" content="summary_large_image" />
        </>
      )}
    </>
  );
}

/** Link visível para o feed Atom, com a explicação do que é um feed. */
export function LinkFeed({ caminho, descricao, className = "botao text-xs" }: { caminho: string; descricao: string; className?: string }) {
  return (
    <a
      href={caminho}
      className={className}
      title={`${descricao} Um leitor de feeds mostra as novidades sem que seja preciso voltar ao site.`}
    >
      <IconeFeed /> Acompanhar (Atom)
    </a>
  );
}
