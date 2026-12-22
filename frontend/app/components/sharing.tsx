/**
 * Page metadata and sharing: `PageMeta` (title, description, canonical URL, Open Graph preview, feed) and the feed
 * link.
 *
 * @module ~/components/sharing
 * @layer presentation
 */
import { useLocation, useRouteLoaderData } from "react-router";
import { IconFeed } from "./icons";
import type { loader as rootLoader } from "~/root";
import { SECTIONS, altText, previewFile, type Preview } from "~/lib/sharing";

const SITE = "NexoPúblico";

/** Preview image (`/imagens/:tipo/:id-vN.png`, see PREVIEW_LAYOUT), with the parameters that define its content and its alt text. */
export type PreviewImage = { path: string; parameters?: Record<string, string | number | null | undefined>; alt: string };

/** Preview image of an item, built from the same `Preview` that generates the image on the server. */
export function previewImage(kind: string, id: string | number, preview: Preview, parameters?: PreviewImage["parameters"]): PreviewImage {
  return { path: `/imagens/${kind}/${previewFile(id)}`, parameters, alt: altText(preview) };
}

/** Image of the path's section (first segment; "/" is the home page), for pages without an image of their own. */
function sectionImage(pathname: string): PreviewImage | null {
  const section = pathname.split("/")[1] || "inicio";
  const s = SECTIONS[section];
  return s ? { path: `/imagens/secao/${previewFile(section)}`, alt: `${s.title}. ${s.text}` } : null;
}

interface PageMetaProps {
  title: string;
  description?: string | null;
  index?: boolean;
  withoutSuffix?: boolean;
  image?: PreviewImage;
  feed?: { path: string; title: string };
}

/**
 * Page metadata in <head> (React 19 hoists it there): title, description, canonical URL, indexing and the
 * sharing preview (Open Graph and X card). Every page uses this component instead of writing standalone <title>
 * and <meta> tags.
 *
 * The canonical URL and og:url are the path without parameters: robots.txt keeps URLs with parameters out of
 * search engines. The image carries the parameters that define the content (e.g. the legislative term). Without
 * NEXO_SITE_URL, the canonical URL and the preview are left out, since they require absolute URLs.
 *
 * @param title - Without the site name, which is appended ("… — NexoPúblico") unless `withoutSuffix` is set.
 * @param index - false on pages that must not appear in search engines or have a preview (search, errors, waiting).
 * @param image - The page's own image; without it, the image of the path's section.
 * @param feed - The page's Atom feed, announced to feed readers (link rel="alternate").
 */
export function PageMeta({ title, description, index = true, withoutSuffix = false, image, feed }: PageMetaProps) {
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
    for (const [key, value] of Object.entries(preview.parameters ?? {})) if (value != null && value !== "") query.set(key, String(value));
    imageUrl = `${siteUrl}${preview.path}${query.size ? `?${query}` : ""}`;
  }

  return (
    <>
      <title>{fullTitle}</title>
      {description && <meta name="description" content={description} />}
      {canonical && <link rel="canonical" href={canonical} />}
      {siteUrl && feed && <link rel="alternate" type="application/atom+xml" title={feed.title} href={siteUrl + feed.path} />}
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

interface FeedLinkProps {
  path: string;
  description: string;
  className?: string;
}

/** Visible link to the Atom feed, with an explanation of what a feed is. */
export function FeedLink({ path, description, className = "btn text-xs" }: FeedLinkProps) {
  return (
    <a href={path} className={className} title={`${description} Um leitor de feeds mostra as novidades sem que seja preciso voltar ao site.`}>
      <IconFeed /> Acompanhar (Atom)
    </a>
  );
}
