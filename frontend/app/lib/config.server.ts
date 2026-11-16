/** Frontend configuration from environment variables (read only on the server). */
export const config = {
  /**
   * Public address of the site (e.g. https://nexopub.gfmachado.dev.br), for absolute links: canonical,
   * share previews, sitemap, feeds and citations. Never inferred from the Host header, which comes from the
   * client. Without it, those parts are left out.
   */
  siteUrl: (process.env.NEXO_SITE_URL ?? "").replace(/\/$/, "") || null,
  /** Public address of the API, for the Swagger and OpenAPI links. */
  apiPublica: (process.env.NEXO_API_PUBLICA_URL ?? process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, ""),
  /** Project repository (the link disappears if it is not set). */
  repositorio: process.env.NEXO_REPOSITORIO_URL || null,
  /** Credential for the API's /interno endpoints (visit recording). Without a password, visits are not counted. */
  interno: process.env.NEXO_INTERNO_SENHA
    ? { usuario: process.env.NEXO_INTERNO_USUARIO || "frontend", senha: process.env.NEXO_INTERNO_SENHA }
    : null,
  /**
   * Header in which the reverse proxy reports the visitor's IP (e.g. X-Real-IP). Used for the per-visitor
   * request limit and for visit counting. Without it, the visitor's IP is unknown.
   */
  cabecalhoIp: process.env.NEXO_CABECALHO_IP || null,
  /** User accounts (docs/spec-contas-ia-infra.md). When disabled, the account pages respond 404. */
  contas: process.env.NEXO_CONTAS === "true",
  /**
   * Isolated admin panel (/painel), where the admin triggers and follows data loads. Requires two things and is
   * enabled only with both: NEXO_PAINEL_SENHA (logs into /painel) and the backend's /admin credential
   * (NEXO_ADMIN_SENHA — the same value as the backend's NEXO_ADMIN_PASSWORD), with which the site's server calls
   * /admin/cargas over the internal network. Without them, the /painel pages respond 404.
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
  /** Contact channel for data subjects (LGPD), in the Privacy Policy. */
  emailPrivacidade: process.env.NEXO_EMAIL_PRIVACIDADE || "privacidade@gfmachado.dev.br",
};

if (process.env.NODE_ENV === "production" && !config.siteUrl) {
  console.warn("[config] NEXO_SITE_URL missing: pages are served without a canonical address, share preview and sitemap.");
}

if (process.env.NODE_ENV === "production" && config.interno && !config.cabecalhoIp) {
  console.warn(
    "[config] NEXO_INTERNO_SENHA without NEXO_CABECALHO_IP: visitor IPs are unknown, and the site's API calls have no per-visitor limit.",
  );
}
