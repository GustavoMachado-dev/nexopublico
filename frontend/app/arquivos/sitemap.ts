import type { Route } from "./+types/sitemap";
import { registrarAcesso } from "~/lib/acessos.server";
import { obterInterno } from "~/lib/api.server";
import { config } from "~/lib/config.server";
import { dataW3c, escaparXml } from "~/lib/xml";

/*
 * Sitemap (protocolo sitemaps.org 0.9). /sitemap.xml é o índice; /sitemaps/paginas.xml lista as páginas fixas
 * e /sitemaps/{tipo}-{n}.xml, as páginas de detalhe, em blocos do tamanho das páginas de /interno/indice
 * (10.000; o limite do protocolo é 50.000). Sem changefreq e priority, que o Google declara ignorar.
 *
 * Os ids vêm do backend (/interno/indice), que aplica o critério de cada tipo: fornecedor com CPF fica de fora.
 * Sem NEXO_SITE_URL ou sem a credencial interna, 404.
 */

type Resumo = { itensPorPagina: number; tipos: { tipo: string; total: number; atualizadoEm: string | null }[] };
type Pagina = { tipo: string; pagina: number; itens: { id: string; atualizadoEm: string | null }[] };

const PAGINAS_FIXAS = [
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

const CABECALHOS = { "Content-Type": "application/xml; charset=utf-8", "Cache-Control": "public, max-age=21600" };

export async function loader({ request, params }: Route.LoaderArgs) {
  const site = config.siteUrl;
  if (!site || !config.interno) return naoEncontrado();
  let resumo: Resumo;
  try {
    resumo = await obterInterno<Resumo>("/interno/indice");
  } catch {
    return new Response("Índice indisponível.", { status: 503, headers: { "Retry-After": "60", "Cache-Control": "no-store" } });
  }
  const atualizacao = resumo.tipos.map((t) => t.atualizadoEm).filter((d): d is string => !!d).sort().at(-1);

  let xml: string | null;
  if (!params.arquivo) xml = indice(site, resumo, atualizacao);
  else if (params.arquivo === "paginas.xml") xml = urlset(PAGINAS_FIXAS.map((c) => url(site + c, atualizacao)));
  else xml = await parte(site, resumo, params.arquivo);
  if (xml == null) return naoEncontrado();

  registrarAcesso(request, "sitemap");
  return new Response(xml, { headers: CABECALHOS });
}

function indice(site: string, resumo: Resumo, atualizacao: string | undefined): string {
  const arquivos = [{ nome: "paginas.xml", atualizadoEm: atualizacao ?? null }];
  for (const t of resumo.tipos) {
    const partes = Math.ceil(t.total / resumo.itensPorPagina);
    for (let n = 1; n <= partes; n++) arquivos.push({ nome: `${t.tipo}-${n}.xml`, atualizadoEm: t.atualizadoEm });
  }
  const itens = arquivos.map(
    (a) => `<sitemap><loc>${escaparXml(`${site}/sitemaps/${a.nome}`)}</loc>${a.atualizadoEm ? `<lastmod>${dataW3c(a.atualizadoEm)}</lastmod>` : ""}</sitemap>`,
  );
  return `<?xml version="1.0" encoding="UTF-8"?>\n<sitemapindex xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${itens.join("\n")}\n</sitemapindex>\n`;
}

/** /sitemaps/{tipo}-{n}.xml; null se o tipo não existe ou n passa do total (a URL não cria entradas novas). */
async function parte(site: string, resumo: Resumo, arquivo: string): Promise<string | null> {
  const m = /^([a-z]+)-([1-9]\d{0,3})\.xml$/.exec(arquivo);
  const tipo = m && resumo.tipos.find((t) => t.tipo === m[1]);
  if (!m || !tipo || Number(m[2]) > Math.ceil(tipo.total / resumo.itensPorPagina)) return null;
  const pagina = await obterInterno<Pagina>(`/interno/indice/${tipo.tipo}`, { pagina: m[2] });
  return urlset(pagina.itens.map((i) => url(`${site}/${tipo.tipo}/${encodeURIComponent(i.id)}`, i.atualizadoEm ?? undefined)));
}

function url(loc: string, atualizadoEm: string | undefined): string {
  return `<url><loc>${escaparXml(loc)}</loc>${atualizadoEm ? `<lastmod>${dataW3c(atualizadoEm)}</lastmod>` : ""}</url>`;
}

function urlset(urls: string[]): string {
  return `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${urls.join("\n")}\n</urlset>\n`;
}

function naoEncontrado() {
  return new Response("Não encontrado.", { status: 404, headers: { "Cache-Control": "no-store" } });
}
