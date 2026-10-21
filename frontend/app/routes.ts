import { type RouteConfig, index, route } from "@react-router/dev/routes";

export default [
  index("routes/home.tsx"),
  route("busca", "routes/busca.tsx"),

  route("deputados", "routes/deputados.tsx"),
  route("deputados/comparar", "routes/comparar.tsx"),
  route("deputados/:id", "routes/deputado/layout.tsx", [
    index("routes/deputado/gastos.tsx"),
    route("votacoes", "routes/deputado/votacoes.tsx"),
    route("proposicoes", "routes/deputado/proposicoes.tsx"),
    route("atuacao", "routes/deputado/atuacao.tsx"),
    route("trajetoria", "routes/deputado/trajetoria.tsx"),
  ]),

  route("gastos", "routes/gastos.tsx"),
  route("fornecedores", "routes/fornecedores.tsx"),
  route("fornecedores/:id", "routes/fornecedor.tsx"),

  route("votacoes", "routes/votacoes.tsx"),
  route("votacoes/:id", "routes/votacao.tsx"),

  route("proposicoes", "routes/proposicoes.tsx"),
  route("proposicoes/:id", "routes/proposicao.tsx"),

  route("partidos", "routes/partidos.tsx"),
  route("partidos/:id", "routes/partido.tsx"),

  route("agenda", "routes/agenda.tsx"),
  route("orgaos", "routes/orgaos.tsx"),
  route("orgaos/:id", "routes/orgao.tsx"),
  route("frentes", "routes/frentes.tsx"),
  route("frentes/:id", "routes/frente.tsx"),

  route("analises", "routes/analises/layout.tsx", [
    index("routes/analises/proximidade.tsx"),
    route("frentes", "routes/analises/frentes.tsx"),
    route("gargalos", "routes/analises/gargalos.tsx"),
    route("outliers", "routes/analises/outliers.tsx"),
  ]),

  route("dados", "routes/dados.tsx"),

  // Gráficos para incorporar em outros sites (sem cabeçalho e rodapé; ver routes/incorporar/layout.tsx).
  route("incorporar", "routes/incorporar/layout.tsx", [
    route("gastos", "routes/incorporar/gastos.tsx"),
    route("deputados/:id/gastos", "routes/incorporar/deputado-gastos.tsx"),
    route("votacoes/:id", "routes/incorporar/votacao.tsx"),
  ]),
  route("sobre", "routes/sobre.tsx"),

  // Rotas de recurso (devolvem um arquivo, sem página): ficam em app/arquivos/, fora de app/routes/.
  route("robots.txt", "arquivos/robots.ts"),
  route("imagens/:tipo/:arquivo", "arquivos/imagem.ts"),
  route("sitemap.xml", "arquivos/sitemap.ts"),
  route("sitemaps/:arquivo", "arquivos/sitemap.ts", { id: "sitemap-parte" }),
  route("feeds/votacoes.xml", "arquivos/feed.ts"),
  route("feeds/deputados/:arquivo", "arquivos/feed.ts", { id: "feed-deputado" }),
  route("feeds/temas/:arquivo", "arquivos/feed.ts", { id: "feed-tema" }),

  route("*", "routes/nao-encontrado.tsx"),
] satisfies RouteConfig;
