/**
 * Atom feeds: /feeds/votacoes.xml (Plenary voting events), /feeds/deputados/:id.xml (votes and authored legislative
 * proposals) and /feeds/temas/:tema.xml (legislative proposals on the topic). 50 entries, newest first. The data
 * changes once a day, with the data load: an entry appears after the data load that brings it.
 *
 * ETag and 304: feed readers poll periodically. Without NEXO_SITE_URL, 404 (links must be absolute).
 *
 * @module ~/resources/feed
 * @layer presentation
 * @route /feeds/votacoes.xml
 * @route /feeds/deputados/:arquivo
 * @route /feeds/temas/:arquivo
 */
import { createHash } from "node:crypto";
import type { Route } from "./+types/feed";
import { recordAccess } from "~/lib/accesses.server";
import { generateAtom, type AtomEntry } from "~/lib/atom";
import { config } from "~/lib/config.server";
import { deputyFeed, themeFeed, votingFeed } from "~/server/feeds.server";

const SUBTITLE =
  "Dados da Câmara dos Deputados, atualizados uma vez por dia; uma entrada aparece depois da carga que a traz. Saiba mais em /sobre#metodologia.";

export async function loader({ request }: Route.LoaderArgs) {
  const site = config.siteUrl;
  if (!site) return notFound();
  const path = new URL(request.url).pathname;
  const domain = new URL(site).host;

  let feed: { id: string; title: string; page: string; entries: AtomEntry[]; detail: string } | null = null;
  if (path === "/feeds/votacoes.xml") {
    feed = {
      id: "feed/votacoes",
      title: "Votações do Plenário — NexoPúblico",
      page: `${site}/votacoes?orgao=PLEN`,
      entries: await votingFeed(site),
      detail: "votacoes",
    };
  } else {
    const m = /^\/feeds\/(deputados|temas)\/([^/]{1,20})\.xml$/.exec(path);
    if (m?.[1] === "deputados") {
      const d = await deputyFeed(site, m[2]);
      if (d)
        feed = {
          id: `feed/deputado/${m[2]}`,
          title: `${d.name}: votos e proposições — NexoPúblico`,
          page: `${site}/deputados/${m[2]}`,
          entries: d.entries,
          detail: "deputado",
        };
    } else if (m?.[1] === "temas") {
      const t = await themeFeed(site, m[2]);
      if (t)
        feed = {
          id: `feed/tema/${m[2]}`,
          title: `Proposições sobre ${t.name} — NexoPúblico`,
          page: `${site}/proposicoes?tema=${m[2]}`,
          entries: t.entries,
          detail: "tema",
        };
    }
  }
  if (!feed) return notFound();

  const xml = generateAtom({ ...feed, subtitle: SUBTITLE, self: site + path }, domain);

  // Changes whenever any entry changes (ids and dates).
  const etag = `W/"${createHash("sha256")
    .update(feed.entries.map((e) => `${e.id}@${e.updated}`).join("|"))
    .digest("base64url")
    .slice(0, 22)}"`;
  recordAccess(request, "feed", feed.detail);
  const headings = { "Content-Type": "application/atom+xml; charset=utf-8", "Cache-Control": "public, max-age=900", ETag: etag };
  if (request.headers.get("If-None-Match") === etag) return new Response(null, { status: 304, headers: headings });
  return new Response(xml, { headers: headings });
}

function notFound() {
  return new Response("Feed não encontrado.", { status: 404, headers: { "Cache-Control": "no-store" } });
}
