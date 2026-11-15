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
  route("frentes", "routes/frentes/layout.tsx", [
    index("routes/frentes/lista.tsx"),
    route("sobreposicao", "routes/frentes/sobreposicao.tsx"),
  ]),
  route("frentes/:id", "routes/frente.tsx"),

  route("analises", "routes/analises/layout.tsx", [
    index("routes/analises/proximidade.tsx"),
    route("gargalos", "routes/analises/gargalos.tsx"),
    route("outliers", "routes/analises/outliers.tsx"),
  ]),

  route("dados", "routes/dados.tsx"),
  route("relatorios", "routes/relatorios.tsx"),

  // Gráficos para incorporar em outros sites (sem cabeçalho e rodapé; ver routes/incorporar/layout.tsx).
  route("incorporar", "routes/incorporar/layout.tsx", [
    route("gastos", "routes/incorporar/gastos.tsx"),
    route("deputados/:id/gastos", "routes/incorporar/deputado-gastos.tsx"),
    route("votacoes/:id", "routes/incorporar/votacao.tsx"),
  ]),
  route("sobre", "routes/sobre.tsx"),
  route("privacidade", "routes/privacidade.tsx"),
  route("termos", "routes/termos.tsx"),

  // Contas (desligadas sem NEXO_CONTAS=true: as páginas respondem 404).
  route("entrar", "routes/entrar.tsx"),
  route("cadastro", "routes/cadastro.tsx"),
  route("recuperar-senha", "routes/recuperar-senha.tsx"),
  route("sair", "routes/sair.tsx"),
  route("seguir", "routes/seguir.tsx"),
  route("descadastro", "routes/descadastro.tsx"),
  route("conta", "routes/conta/layout.tsx", [
    index("routes/conta/sessoes.tsx"),
    route("perfil", "routes/conta/perfil.tsx"),
    route("seguindo", "routes/conta/seguindo.tsx"),
    route("relatorios", "routes/conta/relatorios.tsx"),
    route("chaves", "routes/conta/chaves.tsx"),
    route("uso", "routes/conta/uso.tsx"),
    route("relatorios/:id", "routes/conta/relatorio.tsx"),
    route("dados", "routes/conta/dados.tsx"),
  ]),

  // Painel de administração isolado (desligado sem NEXO_PAINEL_SENHA: as páginas respondem 404). Sem a moldura
  // do site; roda as cargas de dados pelo /admin do backend.
  route("painel", "routes/painel/layout.tsx", [
    index("routes/painel/cargas.tsx"),
    route("entrar", "routes/painel/entrar.tsx"),
    route("sair", "routes/painel/sair.tsx"),
  ]),

  // Endereços antigos que mudaram: redirecionamento permanente (301), sem página.
  route("analises/frentes", "redirecionamentos/sobreposicao-frentes.ts"),

  // Rotas de recurso (devolvem um arquivo, sem página): ficam em app/arquivos/, fora de app/routes/.
  route("robots.txt", "arquivos/robots.ts"),
  route("imagens/:tipo/:arquivo", "arquivos/imagem.ts"),
  route("sitemap.xml", "arquivos/sitemap.ts"),
  route("sitemaps/:arquivo", "arquivos/sitemap.ts", { id: "sitemap-parte" }),
  route("feeds/votacoes.xml", "arquivos/feed.ts"),
  route("feeds/deputados/:arquivo", "arquivos/feed.ts", { id: "feed-deputado" }),
  route("feeds/temas/:arquivo", "arquivos/feed.ts", { id: "feed-tema" }),
  route("conta/exportar", "arquivos/conta-exportar.ts"),
  route("conta/seguimentos", "arquivos/conta-seguimentos.ts"),
  route("relatorios/dados", "arquivos/relatorio-dados.ts"),

  route("*", "routes/nao-encontrado.tsx"),
] satisfies RouteConfig;
