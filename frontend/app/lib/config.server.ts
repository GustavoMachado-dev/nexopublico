/** Configuração do frontend por variáveis de ambiente (lida só no servidor). */
export const config = {
  /**
   * Endereço público do site (ex.: https://nexopub.gfmachado.dev.br), para os links absolutos: canônico,
   * prévias de compartilhamento, sitemap, feeds e citações. Nunca é deduzido do cabeçalho Host, que vem do
   * cliente. Sem ele, essas partes ficam de fora.
   */
  siteUrl: (process.env.NEXO_SITE_URL ?? "").replace(/\/$/, "") || null,
  /** Endereço público da API, para os links do Swagger e do OpenAPI. */
  apiPublica: (process.env.NEXO_API_PUBLICA_URL ?? process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, ""),
  /** Repositório do projeto (o link some se não estiver definido). */
  repositorio: process.env.NEXO_REPOSITORIO_URL || null,
  /** Credencial dos endpoints /interno da API (registro de visitas). Sem senha, as visitas não são contadas. */
  interno: process.env.NEXO_INTERNO_SENHA
    ? { usuario: process.env.NEXO_INTERNO_USUARIO || "frontend", senha: process.env.NEXO_INTERNO_SENHA }
    : null,
  /**
   * Cabeçalho em que o proxy reverso informa o IP do visitante (ex.: X-Real-IP). É usado no limite de
   * requisições por visitante e na contagem de visitas. Sem ele, o IP do visitante é desconhecido.
   */
  cabecalhoIp: process.env.NEXO_CABECALHO_IP || null,
  /** Contas de usuário (docs/spec-contas-ia-infra.md). Desligadas, as páginas de conta respondem 404. */
  contas: process.env.NEXO_CONTAS === "true",
  /**
   * Painel de administração isolado (/painel), por onde o admin dispara e acompanha as cargas de dados. Exige
   * duas coisas e só liga com as duas: NEXO_PAINEL_SENHA (entra no /painel) e a credencial de /admin do backend
   * (NEXO_ADMIN_SENHA — o mesmo valor do NEXO_ADMIN_PASSWORD do backend), com que o servidor do site chama
   * /admin/cargas pela rede interna. Sem elas, as páginas de /painel respondem 404.
   */
  painel:
    process.env.NEXO_PAINEL_SENHA && (process.env.NEXO_ADMIN_SENHA || process.env.NEXO_ADMIN_PASSWORD)
      ? {
          senha: process.env.NEXO_PAINEL_SENHA,
          admin: {
            usuario: process.env.NEXO_ADMIN_USUARIO || process.env.NEXO_ADMIN_USER || "admin",
            senha: (process.env.NEXO_ADMIN_SENHA || process.env.NEXO_ADMIN_PASSWORD) as string,
          },
        }
      : null,
  /** Canal de contato dos titulares (LGPD), na Política de privacidade. */
  emailPrivacidade: process.env.NEXO_EMAIL_PRIVACIDADE || "privacidade@gfmachado.dev.br",
};

if (process.env.NODE_ENV === "production" && !config.siteUrl) {
  console.warn("[config] NEXO_SITE_URL ausente: as páginas saem sem endereço canônico, prévia de compartilhamento e sitemap.");
}

if (process.env.NODE_ENV === "production" && config.interno && !config.cabecalhoIp) {
  console.warn(
    "[config] NEXO_INTERNO_SENHA sem NEXO_CABECALHO_IP: o IP dos visitantes é desconhecido, e as chamadas do site à API ficam sem limite por visitante.",
  );
}
