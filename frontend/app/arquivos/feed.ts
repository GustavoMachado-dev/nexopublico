import { createHash } from "node:crypto";
import type { Route } from "./+types/feed";
import { registrarAcesso } from "~/lib/acessos.server";
import { gerarAtom, type EntradaAtom } from "~/lib/atom";
import { config } from "~/lib/config.server";
import { feedDeputado, feedTema, feedVotacoes } from "~/server/feeds.server";

/*
 * Feeds Atom: /feeds/votacoes.xml (votações do Plenário), /feeds/deputados/:id.xml (votos e proposições de
 * autoria) e /feeds/temas/:tema.xml (proposições do tema). 50 entradas, da mais recente para a mais antiga. Os
 * dados mudam uma vez por dia, com a carga: a entrada aparece depois da carga que a traz.
 *
 * ETag e 304: leitores de feed consultam periodicamente. Sem NEXO_SITE_URL, 404 (os links precisam ser absolutos).
 */

const SUBTITULO =
  "Dados da Câmara dos Deputados, atualizados uma vez por dia; uma entrada aparece depois da carga que a traz. Método em /sobre#metodologia.";

export async function loader({ request }: Route.LoaderArgs) {
  const site = config.siteUrl;
  if (!site) return naoEncontrado();
  const caminho = new URL(request.url).pathname;
  const dominio = new URL(site).host;

  let feed: { id: string; titulo: string; pagina: string; entradas: EntradaAtom[]; detalhe: string } | null = null;
  if (caminho === "/feeds/votacoes.xml") {
    feed = { id: "feed/votacoes", titulo: "Votações do Plenário — NexoPúblico", pagina: `${site}/votacoes?orgao=PLEN`, entradas: await feedVotacoes(site), detalhe: "votacoes" };
  } else {
    const m = /^\/feeds\/(deputados|temas)\/([^/]{1,20})\.xml$/.exec(caminho);
    if (m?.[1] === "deputados") {
      const d = await feedDeputado(site, m[2]);
      if (d) feed = { id: `feed/deputado/${m[2]}`, titulo: `${d.nome}: votos e proposições — NexoPúblico`, pagina: `${site}/deputados/${m[2]}`, entradas: d.entradas, detalhe: "deputado" };
    } else if (m?.[1] === "temas") {
      const t = await feedTema(site, m[2]);
      if (t) feed = { id: `feed/tema/${m[2]}`, titulo: `Proposições sobre ${t.nome} — NexoPúblico`, pagina: `${site}/proposicoes?tema=${m[2]}`, entradas: t.entradas, detalhe: "tema" };
    }
  }
  if (!feed) return naoEncontrado();

  const xml = gerarAtom({ ...feed, subtitulo: SUBTITULO, self: site + caminho }, dominio);
  // Muda quando muda alguma entrada (ids e datas).
  const etag = `W/"${createHash("sha256").update(feed.entradas.map((e) => `${e.id}@${e.atualizado}`).join("|")).digest("base64url").slice(0, 22)}"`;
  registrarAcesso(request, "feed", feed.detalhe);
  const cabecalhos = { "Content-Type": "application/atom+xml; charset=utf-8", "Cache-Control": "public, max-age=900", ETag: etag };
  if (request.headers.get("If-None-Match") === etag) return new Response(null, { status: 304, headers: cabecalhos });
  return new Response(xml, { headers: cabecalhos });
}

function naoEncontrado() {
  return new Response("Feed não encontrado.", { status: 404, headers: { "Cache-Control": "no-store" } });
}
