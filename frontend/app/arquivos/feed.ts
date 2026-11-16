import { createHash } from "node:crypto";
import type { Route } from "./+types/feed";
import { recordAccess } from "~/lib/acessos.server";
import { generateAtom, type AtomEntry } from "~/lib/atom";
import { config } from "~/lib/config.server";
import { deputyFeed, themeFeed, votingFeed } from "~/server/feeds.server";

/*
 * Feeds Atom: /feeds/votacoes.xml (votações do Plenário), /feeds/deputados/:id.xml (votos e proposições de
 * autoria) e /feeds/temas/:tema.xml (proposições do tema). 50 entradas, da mais recente para a mais antiga. Os
 * dados mudam uma vez por dia, com a carga: a entrada aparece depois da carga que a traz.
 *
 * ETag e 304: leitores de feed consultam periodicamente. Sem NEXO_SITE_URL, 404 (os links precisam ser absolutos).
 */

const SUBTITLE =
  "Dados da Câmara dos Deputados, atualizados uma vez por dia; uma entrada aparece depois da carga que a traz. Método em /sobre#metodologia.";

export async function loader({ request }: Route.LoaderArgs) {
  const site = config.siteUrl;
  if (!site) return notFound();
  const path = new URL(request.url).pathname;
  const domain = new URL(site).host;

  let feed: { id: string; titulo: string; pagina: string; entradas: AtomEntry[]; detalhe: string } | null = null;
  if (path === "/feeds/votacoes.xml") {
    feed = { id: "feed/votacoes", titulo: "Votações do Plenário — NexoPúblico", pagina: `${site}/votacoes?orgao=PLEN`, entradas: await votingFeed(site), detalhe: "votacoes" };
  } else {
    const m = /^\/feeds\/(deputados|temas)\/([^/]{1,20})\.xml$/.exec(path);
    if (m?.[1] === "deputados") {
      const d = await deputyFeed(site, m[2]);
      if (d) feed = { id: `feed/deputado/${m[2]}`, titulo: `${d.nome}: votos e proposições — NexoPúblico`, pagina: `${site}/deputados/${m[2]}`, entradas: d.entradas, detalhe: "deputado" };
    } else if (m?.[1] === "temas") {
      const t = await themeFeed(site, m[2]);
      if (t) feed = { id: `feed/tema/${m[2]}`, titulo: `Proposições sobre ${t.nome} — NexoPúblico`, pagina: `${site}/proposicoes?tema=${m[2]}`, entradas: t.entradas, detalhe: "tema" };
    }
  }
  if (!feed) return notFound();

  const xml = generateAtom({ ...feed, subtitulo: SUBTITLE, self: site + path }, domain);
  // Muda quando muda alguma entrada (ids e datas).
  const etag = `W/"${createHash("sha256").update(feed.entradas.map((e) => `${e.id}@${e.atualizado}`).join("|")).digest("base64url").slice(0, 22)}"`;
  recordAccess(request, "feed", feed.detalhe);
  const headings = { "Content-Type": "application/atom+xml; charset=utf-8", "Cache-Control": "public, max-age=900", ETag: etag };
  if (request.headers.get("If-None-Match") === etag) return new Response(null, { status: 304, headers: headings });
  return new Response(xml, { headers: headings });
}

function notFound() {
  return new Response("Feed não encontrado.", { status: 404, headers: { "Cache-Control": "no-store" } });
}
