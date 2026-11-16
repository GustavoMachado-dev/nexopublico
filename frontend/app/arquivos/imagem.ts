import type { Route } from "./+types/imagem";
import { recordAccess } from "~/lib/acessos.server";
import { config } from "~/lib/config.server";
import { abntDate } from "~/lib/citacao";
import { pngImage, ServerBusy } from "~/lib/imagem.server";
import { itemPreview } from "~/server/compartilhamento.server";
import { dataStatus } from "~/server/referencias.server";

/*
 * /imagens/:tipo/:id.png — imagem de prévia de compartilhamento (Open Graph) de uma página. Tipos: deputados,
 * votacoes, proposicoes, partidos, frentes, orgaos, fornecedores e secao (listagens e análises). Parâmetros
 * aceitos: legislatura (deputados, partidos) e ano (orgaos, fornecedores), validados contra a base.
 *
 * Guardada por uma hora no navegador e um dia no Cloudflare; o ETag muda quando os dados mudam.
 */

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = /^(.{1,40})\.png$/.exec(params.arquivo ?? "")?.[1];
  const item = id ? await itemPreview(params.tipo ?? "", id, new URL(request.url).searchParams) : null;
  if (!item) return new Response("Imagem não encontrada.", { status: 404, headers: { "Cache-Control": "no-store" } });

  const version = await dataVersion();
  const key = [params.tipo, id, ...Object.entries(item.parametros).map(([k, v]) => `${k}=${v}`), version ?? ""].join("|");
  const etag = `W/"${Buffer.from(key).toString("base64url")}"`;
  recordAccess(request, "imagem");
  if (request.headers.get("If-None-Match") === etag) return new Response(null, { status: 304, headers: { ETag: etag } });

  const domain = config.siteUrl ? new URL(config.siteUrl).host : "NexoPúblico";
  const footer = `Dados: Câmara dos Deputados${version ? ` · carga de ${abntDate(version)}` : ""} · ${domain}`;
  try {
    const png = await pngImage(key, item.previa, footer);
    return new Response(png, {
      headers: {
        "Content-Type": "image/png",
        "Cache-Control": "public, max-age=3600, s-maxage=86400",
        ETag: etag,
      },
    });
  } catch (e) {
    if (!(e instanceof ServerBusy)) throw e;
    return new Response("Muitas imagens sendo geradas agora.", { status: 503, headers: { "Retry-After": "5", "Cache-Control": "no-store" } });
  }
}

/** Data da última carga concluída: entra na chave do cache e no rodapé da imagem. */
async function dataVersion(): Promise<string | null> {
  try {
    const { cargas: loads } = await dataStatus();
    return loads.map((c) => c.concluidaEm).filter((c): c is string => !!c).sort().at(-1) ?? null;
  } catch {
    return null;
  }
}
