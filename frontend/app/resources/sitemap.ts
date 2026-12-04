/**
 * Sitemap (sitemaps.org protocol 0.9). /sitemap.xml is the index; /sitemaps/paginas.xml lists the fixed pages and
 * /sitemaps/{tipo}-{n}.xml the detail pages, in chunks the size of /interno/indice pages (10,000; the protocol limit
 * is 50,000). No changefreq or priority, which Google states it ignores.
 *
 * The ids come from the backend (/interno/indice), which applies each type's criteria: suppliers with a CPF are left
 * out. Without NEXO_SITE_URL or without the internal credential, 404.
 *
 * @module ~/resources/sitemap
 * @layer presentation
 * @route /sitemap.xml
 * @route /sitemaps/:arquivo
 */
import type { Route } from "./+types/sitemap";
import { recordAccess } from "~/lib/accesses.server";
import { backend } from "~/infra/container.server";
import { config } from "~/lib/config.server";
import { w3cDate, escapeXml } from "~/lib/xml";

type Summary = { itensPorPagina: number; tipos: { tipo: string; total: number; atualizadoEm: string | null }[] };
type Page = { tipo: string; pagina: number; itens: { id: string; atualizadoEm: string | null }[] };

const FIXED_PAGES = [
  "/",
  "/deputados",
  "/gastos",
  "/fornecedores",
  "/votacoes",
  "/proposicoes",
  "/partidos",
  "/orgaos",
  "/agenda",
  "/frentes",
  "/frentes/sobreposicao",
  "/analises",
  "/analises/gargalos",
  "/analises/outliers",
  "/dados",
  "/sobre",
];

const HEADERS = { "Content-Type": "application/xml; charset=utf-8", "Cache-Control": "public, max-age=21600" };

export async function loader({ request, params }: Route.LoaderArgs) {
  const site = config.siteUrl;
  if (!site || !config.internal) return notFound();
  let summary: Summary;
  try {
    summary = await backend.internal.get<Summary>("/interno/indice");
  } catch {
    return new Response("Índice indisponível.", { status: 503, headers: { "Retry-After": "60", "Cache-Control": "no-store" } });
  }
  const update = summary.tipos
    .map((t) => t.atualizadoEm)
    .filter((d): d is string => !!d)
    .sort()
    .at(-1);

  let xml: string | null;
  if (!params.arquivo) xml = index(site, summary, update);
  else if (params.arquivo === "paginas.xml") xml = urlset(FIXED_PAGES.map((c) => url(site + c, update)));
  else xml = await part(site, summary, params.arquivo);
  if (xml == null) return notFound();

  recordAccess(request, "sitemap");
  return new Response(xml, { headers: HEADERS });
}

function index(site: string, summary: Summary, update: string | undefined): string {
  const files = [{ name: "paginas.xml", updatedAt: update ?? null }];
  for (const t of summary.tipos) {
    const parts = Math.ceil(t.total / summary.itensPorPagina);
    for (let n = 1; n <= parts; n++) files.push({ name: `${t.tipo}-${n}.xml`, updatedAt: t.atualizadoEm });
  }
  const items = files.map(
    (a) =>
      `<sitemap><loc>${escapeXml(`${site}/sitemaps/${a.name}`)}</loc>${a.updatedAt ? `<lastmod>${w3cDate(a.updatedAt)}</lastmod>` : ""}</sitemap>`,
  );
  return `<?xml version="1.0" encoding="UTF-8"?>\n<sitemapindex xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${items.join("\n")}\n</sitemapindex>\n`;
}

/** /sitemaps/{tipo}-{n}.xml; null if the type does not exist or n exceeds the total (the URL creates no entries). */
async function part(site: string, summary: Summary, file: string): Promise<string | null> {
  const m = /^([a-z]+)-([1-9]\d{0,3})\.xml$/.exec(file);
  const kind = m && summary.tipos.find((t) => t.tipo === m[1]);
  if (!m || !kind || Number(m[2]) > Math.ceil(kind.total / summary.itensPorPagina)) return null;
  const page = await backend.internal.get<Page>(`/interno/indice/${kind.tipo}`, { pagina: m[2] });
  return urlset(page.itens.map((i) => url(`${site}/${kind.tipo}/${encodeURIComponent(i.id)}`, i.atualizadoEm ?? undefined)));
}

function url(loc: string, updatedAt: string | undefined): string {
  return `<url><loc>${escapeXml(loc)}</loc>${updatedAt ? `<lastmod>${w3cDate(updatedAt)}</lastmod>` : ""}</url>`;
}

function urlset(urls: string[]): string {
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls.join("\n")}\n</urlset>\n`;
}

function notFound() {
  return new Response("Não encontrado.", { status: 404, headers: { "Cache-Control": "no-store" } });
}
