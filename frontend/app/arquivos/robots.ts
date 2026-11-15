import { config } from "~/lib/config.server";

/*
 * /robots.txt. Era um arquivo estático em public/; é uma rota porque a linha do sitemap leva o endereço
 * absoluto do site (NEXO_SITE_URL), que só o servidor conhece.
 */

const POLITICA = `# NexoPúblico: política de rastreamento
#
# Os dados vêm dos Dados Abertos da Câmara dos Deputados (https://dadosabertos.camara.leg.br). Para obter o
# conjunto completo, use a fonte original ou a API deste site, documentada em /swagger-ui.html, em vez de
# percorrer as páginas.
#
# A API aplica limite de requisições por IP: 120 por minuto, com rajada de 40. Acima disso, a resposta é
# HTTP 429 com o cabeçalho Retry-After, em segundos.
#
# Excluídos do rastreamento:
#   /api/   respostas em JSON (use a API diretamente, dentro do limite)
#   /busca  resultados de busca
#   /*?     páginas com parâmetros (filtros, ordenação, paginação, comparações), cujo número de combinações
#           não tem limite prático. Efeito: de cada listagem, só a página inicial é rastreada; as páginas de
#           detalhe são rastreadas quando alcançadas por links sem parâmetros.

User-agent: *
Disallow: /api/
Disallow: /busca
Disallow: /painel
Disallow: /*?
Crawl-delay: 5
`;

export function loader() {
  const sitemap = config.siteUrl ? `\nSitemap: ${config.siteUrl}/sitemap.xml\n` : "";
  return new Response(POLITICA + sitemap, {
    headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "public, max-age=86400" },
  });
}
