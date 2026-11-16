import { useLocation, useRouteLoaderData } from "react-router";
import { IconFeed } from "./icones";
import type { loader as rootLoader } from "~/root";
import { SECTIONS, altText, type Preview } from "~/lib/compartilhamento";

const SITE = "NexoPúblico";

/** Imagem de prévia (/imagens/:tipo/:id.png), com os parâmetros que definem o conteúdo e o texto alternativo. */
export type PreviewImage = { caminho: string; parametros?: Record<string, string | number | null | undefined>; alt: string };

/** Imagem de prévia de um item, a partir da mesma Previa que gera a imagem no servidor. */
export function previewImage(kind: string, id: string | number, preview: Preview, parameters?: PreviewImage["parametros"]): PreviewImage {
  return { caminho: `/imagens/${kind}/${id}.png`, parametros: parameters, alt: altText(preview) };
}

/** Imagem da seção do caminho (primeiro segmento; "/" é o início), para páginas sem imagem própria. */
function sectionImage(pathname: string): PreviewImage | null {
  const section = pathname.split("/")[1] || "inicio";
  const s = SECTIONS[section];
  return s ? { caminho: `/imagens/secao/${section}.png`, alt: `${s.titulo}. ${s.texto}` } : null;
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
export function PageMeta({
  titulo: title,
  descricao: description,
  indexar: index = true,
  semSufixo: withoutSuffix = false,
  imagem: image,
  feed,
}: {
  titulo: string;
  descricao?: string | null;
  indexar?: boolean;
  semSufixo?: boolean;
  imagem?: PreviewImage;
  feed?: { caminho: string; titulo: string };
}) {
  const siteUrl = useRouteLoaderData<typeof rootLoader>("root")?.siteUrl;
  const { pathname } = useLocation();
  const fullTitle = withoutSuffix ? title : `${title} — ${SITE}`;
  if (!index) {
    return (
      <>
        <title>{fullTitle}</title>
        <meta name="robots" content="noindex" />
      </>
    );
  }

  const canonical = siteUrl ? siteUrl + pathname : null;
  const preview = image ?? sectionImage(pathname);
  const previewDescription = description ?? (preview ? preview.alt : null);
  let imageUrl: string | null = null;
  if (siteUrl && preview) {
    const query = new URLSearchParams();
    for (const [key, value] of Object.entries(preview.parametros ?? {})) if (value != null && value !== "") query.set(key, String(value));
    imageUrl = `${siteUrl}${preview.caminho}${query.size ? `?${query}` : ""}`;
  }

  return (
    <>
      <title>{fullTitle}</title>
      {description && <meta name="description" content={description} />}
      {canonical && <link rel="canonical" href={canonical} />}
      {siteUrl && feed && <link rel="alternate" type="application/atom+xml" title={feed.titulo} href={siteUrl + feed.caminho} />}
      {canonical && (
        <>
          <meta property="og:site_name" content={SITE} />
          <meta property="og:locale" content="pt_BR" />
          <meta property="og:type" content="website" />
          <meta property="og:title" content={title} />
          {previewDescription && <meta property="og:description" content={previewDescription} />}
          <meta property="og:url" content={canonical} />
        </>
      )}
      {imageUrl && preview && (
        <>
          <meta property="og:image" content={imageUrl} />
          <meta property="og:image:type" content="image/png" />
          <meta property="og:image:width" content="1200" />
          <meta property="og:image:height" content="630" />
          <meta property="og:image:alt" content={preview.alt} />
          <meta name="twitter:card" content="summary_large_image" />
        </>
      )}
    </>
  );
}

/** Link visível para o feed Atom, com a explicação do que é um feed. */
export function FeedLink({ caminho: path, descricao: description, className = "botao text-xs" }: { caminho: string; descricao: string; className?: string }) {
  return (
    <a
      href={path}
      className={className}
      title={`${description} Um leitor de feeds mostra as novidades sem que seja preciso voltar ao site.`}
    >
      <IconFeed /> Acompanhar (Atom)
    </a>
  );
}
