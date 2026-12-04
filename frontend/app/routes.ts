/**
 * Route table: which module answers each URL. The URLs are in Portuguese, the site's public contract.
 *
 * @module ~/routes
 * @layer presentation
 */
import { type RouteConfig, index, route } from "@react-router/dev/routes";

export default [
  index("routes/home.tsx"),
  route("busca", "routes/search.tsx"),

  route("deputados", "routes/deputies.tsx"),
  route("deputados/comparar", "routes/compare.tsx"),
  route("deputados/:id", "routes/deputy/layout.tsx", [
    index("routes/deputy/spending.tsx"),
    route("votacoes", "routes/deputy/voting.tsx"),
    route("proposicoes", "routes/deputy/proposals.tsx"),
    route("atuacao", "routes/deputy/activity.tsx"),
    route("trajetoria", "routes/deputy/trajectory.tsx"),
  ]),

  route("gastos", "routes/spending.tsx"),
  route("fornecedores", "routes/suppliers.tsx"),
  route("fornecedores/:id", "routes/supplier.tsx"),

  route("votacoes", "routes/voting-events.tsx"),
  route("votacoes/:id", "routes/voting-event.tsx"),

  route("proposicoes", "routes/proposals.tsx"),
  route("proposicoes/:id", "routes/proposal.tsx"),

  route("partidos", "routes/parties.tsx"),
  route("partidos/:id", "routes/party.tsx"),

  route("agenda", "routes/agenda.tsx"),
  route("orgaos", "routes/bodies.tsx"),
  route("orgaos/:id", "routes/body.tsx"),
  route("frentes", "routes/fronts/layout.tsx", [
    index("routes/fronts/list.tsx"),
    route("sobreposicao", "routes/fronts/overlap.tsx"),
  ]),
  route("frentes/:id", "routes/front.tsx"),

  route("analises", "routes/analyses/layout.tsx", [
    index("routes/analyses/proximity.tsx"),
    route("gargalos", "routes/analyses/bottlenecks.tsx"),
    route("outliers", "routes/analyses/outliers.tsx"),
  ]),

  route("dados", "routes/data.tsx"),
  route("relatorios", "routes/reports.tsx"),

  // Charts to embed in other sites (no header or footer; see routes/embed/layout.tsx).
  route("incorporar", "routes/embed/layout.tsx", [
    route("gastos", "routes/embed/spending.tsx"),
    route("deputados/:id/gastos", "routes/embed/deputy-spending.tsx"),
    route("votacoes/:id", "routes/embed/voting-event.tsx"),
  ]),
  route("sobre", "routes/about.tsx"),
  route("privacidade", "routes/privacy.tsx"),
  route("termos", "routes/terms.tsx"),

  // Accounts (disabled without NEXO_CONTAS=true: the pages respond 404).
  route("entrar", "routes/sign-in.tsx"),
  route("cadastro", "routes/sign-up.tsx"),
  route("recuperar-senha", "routes/recover-password.tsx"),
  route("sair", "routes/sign-out.tsx"),
  route("seguir", "routes/follow.tsx"),
  route("descadastro", "routes/unsubscribe.tsx"),
  route("conta", "routes/account/layout.tsx", [
    index("routes/account/sessions.tsx"),
    route("perfil", "routes/account/profile.tsx"),
    route("seguindo", "routes/account/following.tsx"),
    route("relatorios", "routes/account/reports.tsx"),
    route("chaves", "routes/account/keys.tsx"),
    route("uso", "routes/account/usage.tsx"),
    route("relatorios/:id", "routes/account/report.tsx"),
    route("dados", "routes/account/data.tsx"),
  ]),

  // Isolated admin panel (disabled without NEXO_PAINEL_SENHA: the pages respond 404). Without the site frame; runs
  // the data loads through the backend's /admin.
  route("painel", "routes/panel/layout.tsx", [
    index("routes/panel/loads.tsx"),
    route("entrar", "routes/panel/sign-in.tsx"),
    route("sair", "routes/panel/sign-out.tsx"),
  ]),

  // Old addresses that changed: permanent redirect (301), no page.
  route("analises/frentes", "redirects/front-overlap.ts"),

  // Resource routes (return a file, no page): they live in app/resources/, outside app/routes/.
  route("robots.txt", "resources/robots.ts"),
  route("imagens/:tipo/:arquivo", "resources/image.ts"),
  route("sitemap.xml", "resources/sitemap.ts"),
  route("sitemaps/:arquivo", "resources/sitemap.ts", { id: "sitemap-parte" }),
  route("feeds/votacoes.xml", "resources/feed.ts"),
  route("feeds/deputados/:arquivo", "resources/feed.ts", { id: "feed-deputado" }),
  route("feeds/temas/:arquivo", "resources/feed.ts", { id: "feed-tema" }),
  route("conta/exportar", "resources/account-export.ts"),
  route("conta/seguimentos", "resources/account-follows.ts"),
  route("relatorios/dados", "resources/report-data.ts"),

  route("*", "routes/not-found.tsx"),
] satisfies RouteConfig;
