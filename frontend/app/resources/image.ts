/**
 * /imagens/:tipo/:id-vN.png — a page's share preview image (Open Graph); N is the layout version (PREVIEW_LAYOUT), and
 * names without it, from links shared before, still work. Types: `deputados`, `votacoes`, `proposicoes`,
 * `partidos`, `frentes`, `orgaos`, `fornecedores` and `secao` (listings and analyses). Accepted parameters:
 * `legislatura` (`deputados`, `partidos`) and `ano` (`orgaos`, `fornecedores`), validated against the database.
 *
 * Cached for one hour in the browser and one day at Cloudflare; the ETag changes when the data or the layout changes.
 *
 * @module ~/resources/image
 * @layer presentation
 * @route /imagens/:tipo/:arquivo
 */
import type { Route } from "./+types/image";
import { recordAccess } from "~/lib/accesses.server";
import { config } from "~/lib/config.server";
import { abntDate, latestLoad } from "~/lib/citation";
import { pngImage, ServerBusy } from "~/lib/image.server";
import { PREVIEW_LAYOUT } from "~/lib/sharing";
import { itemPreview } from "~/server/sharing.server";
import { dataStatus } from "~/server/references.server";

const CACHE_CONTROL = "public, max-age=3600, s-maxage=86400";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = /^(.{1,40}?)(?:-v\d+)?\.png$/.exec(params.arquivo ?? "")?.[1];
  const item = id ? await itemPreview(params.tipo ?? "", id, new URL(request.url).searchParams) : null;
  if (!item) return new Response("Imagem não encontrada.", { status: 404, headers: { "Cache-Control": "no-store" } });

  const version = await dataVersion();
  const key = [params.tipo, id, ...Object.entries(item.parameters).map(([k, v]) => `${k}=${v}`), version ?? "", `v${PREVIEW_LAYOUT}`].join("|");
  const etag = `W/"${Buffer.from(key).toString("base64url")}"`;
  // A 304 repeats the 200's caching headers: a cache replaces the stored ones with those of the 304 (RFC 9111, 4.3.4).
  const caching = { "Cache-Control": CACHE_CONTROL, ETag: etag };
  recordAccess(request, "imagem");
  if (request.headers.get("If-None-Match") === etag) return new Response(null, { status: 304, headers: caching });

  const domain = config.siteUrl ? new URL(config.siteUrl).host : "NexoPúblico";
  const footer = `Dados: Câmara dos Deputados${version ? ` · carga de ${abntDate(version)}` : ""} · ${domain}`;
  try {
    const png = await pngImage(key, item.preview, footer);
    return new Response(png, {
      headers: { "Content-Type": "image/png", ...caching },
    });
  } catch (e) {
    if (!(e instanceof ServerBusy)) throw e;
    return new Response("Muitas imagens sendo geradas agora.", { status: 503, headers: { "Retry-After": "5", "Cache-Control": "no-store" } });
  }
}

/** Date of the latest completed data load: part of the cache key and of the image footer. */
async function dataVersion(): Promise<string | null> {
  try {
    return latestLoad((await dataStatus()).cargas);
  } catch {
    return null;
  }
}
