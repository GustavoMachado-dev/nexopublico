import type { Route } from "./+types/imagem";
import { registrarAcesso } from "~/lib/acessos.server";
import { config } from "~/lib/config.server";
import { dataAbnt } from "~/lib/citacao";
import { imagemPng, ServidorOcupado } from "~/lib/imagem.server";
import { previaDoItem } from "~/server/compartilhamento.server";
import { situacaoDados } from "~/server/referencias.server";

/*
 * /imagens/:tipo/:id.png — imagem de prévia de compartilhamento (Open Graph) de uma página. Tipos: deputados,
 * votacoes, proposicoes, partidos, frentes, orgaos, fornecedores e secao (listagens e análises). Parâmetros
 * aceitos: legislatura (deputados, partidos) e ano (orgaos, fornecedores), validados contra a base.
 *
 * Guardada por uma hora no navegador e um dia no Cloudflare; o ETag muda quando os dados mudam.
 */

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = /^(.{1,40})\.png$/.exec(params.arquivo ?? "")?.[1];
  const item = id ? await previaDoItem(params.tipo ?? "", id, new URL(request.url).searchParams) : null;
  if (!item) return new Response("Imagem não encontrada.", { status: 404, headers: { "Cache-Control": "no-store" } });

  const versao = await versaoDados();
  const chave = [params.tipo, id, ...Object.entries(item.parametros).map(([k, v]) => `${k}=${v}`), versao ?? ""].join("|");
  const etag = `W/"${Buffer.from(chave).toString("base64url")}"`;
  registrarAcesso(request, "imagem");
  if (request.headers.get("If-None-Match") === etag) return new Response(null, { status: 304, headers: { ETag: etag } });

  const dominio = config.siteUrl ? new URL(config.siteUrl).host : "NexoPúblico";
  const rodape = `Dados: Câmara dos Deputados${versao ? ` · carga de ${dataAbnt(versao)}` : ""} · ${dominio}`;
  try {
    const png = await imagemPng(chave, item.previa, rodape);
    return new Response(png, {
      headers: {
        "Content-Type": "image/png",
        "Cache-Control": "public, max-age=3600, s-maxage=86400",
        ETag: etag,
      },
    });
  } catch (e) {
    if (!(e instanceof ServidorOcupado)) throw e;
    return new Response("Muitas imagens sendo geradas agora.", { status: 503, headers: { "Retry-After": "5", "Cache-Control": "no-store" } });
  }
}

/** Data da última carga concluída: entra na chave do cache e no rodapé da imagem. */
async function versaoDados(): Promise<string | null> {
  try {
    const { cargas } = await situacaoDados();
    return cargas.map((c) => c.concluidaEm).filter((c): c is string => !!c).sort().at(-1) ?? null;
  } catch {
    return null;
  }
}
