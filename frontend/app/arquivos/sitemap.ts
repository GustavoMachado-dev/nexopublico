import type { Route } from "./+types/sitemap";
import { recordAccess } from "~/lib/acessos.server";
import { getInternal } from "~/lib/api.server";
import { config } from "~/lib/config.server";
import { w3cDate, escapeXml } from "~/lib/xml";

/*
 * Sitemap (protocolo sitemaps.org 0.9). /sitemap.xml é o índice; /sitemaps/paginas.xml lista as páginas fixas
 * e /sitemaps/{tipo}-{n}.xml, as páginas de detalhe, em blocos do tamanho das páginas de /interno/indice
 * (10.000; o limite do protocolo é 50.000). Sem changefreq e priority, que o Google declara ignorar.
 *
 * Os ids vêm do backend (/interno/indice), que aplica o critério de cada tipo: fornecedor com CPF fica de fora.
 * Sem NEXO_SITE_URL ou sem a credencial interna, 404.
 */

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
  if (!site || !config.interno) return notFound();
  let summary: Summary;
  try {
    summary = await getInternal<Summary>("/interno/indice");
  } catch {
    return new Response("Índice indisponível.", { status: 503, headers: { "Retry-After": "60", "Cache-Control": "no-store" } });
  }
  const update = summary.tipos.map((t) => t.atualizadoEm).filter((d): d is string => !!d).sort().at(-1);

  let xml: string | null;
  if (!params.arquivo) xml = index(site, summary, update);
  else if (params.arquivo === "paginas.xml") xml = urlset(FIXED_PAGES.map((c) => url(site + c, update)));
  else xml = await part(site, summary, params.arquivo);
  if (xml == null) return notFound();

  recordAccess(request, "sitemap");
  return new Response(xml, { headers: HEADERS });
}

function index(site: string, summary: Summary, update: string | undefined): string {
  const files = [{ nome: "paginas.xml", atualizadoEm: update ?? null }];
  for (const t of summary.tipos) {
    const parts = Math.ceil(t.total / summary.itensPorPagina);
    for (let n = 1; n <= parts; n++) files.push({ nome: `${t.tipo}-${n}.xml`, atualizadoEm: t.atualizadoEm });
  }
  const items = files.map(
    (a) => `<sitemap><loc>${escapeXml(`${site}/sitemaps/${a.nome}`)}</loc>${a.atualizadoEm ? `<lastmod>${w3cDate(a.atualizadoEm)}</lastmod>` : ""}</sitemap>`,
  );
  return `<?xml version="1.0" encoding="UTF-8"?>\n<sitemapindex xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${items.join("\n")}\n</sitemapindex>\n`;
}

/** /sitemaps/{tipo}-{n}.xml; null se o tipo não existe ou n passa do total (a URL não cria entradas novas). */
async function part(site: string, summary: Summary, file: string): Promise<string | null> {
  const m = /^([a-z]+)-([1-9]\d{0,3})\.xml$/.exec(file);
  const kind = m && summary.tipos.find((t) => t.tipo === m[1]);
  if (!m || !kind || Number(m[2]) > Math.ceil(kind.total / summary.itensPorPagina)) return null;
  const page = await getInternal<Page>(`/interno/indice/${kind.tipo}`, { pagina: m[2] });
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
