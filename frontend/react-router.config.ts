import type { Config } from "@react-router/dev/config";

// Behind the proxy, request.url arrives as http:// (the site server, app/infra/server, does not trust
// X-Forwarded-Proto), so React Router's CSRF check would refuse the https:// Origin of every form. The site's own host,
// from NEXO_SITE_URL at build time (Dockerfile ARG), is allowed; lib/account.server and lib/panel.server still check
// the full origin on each POST.
const siteHost = process.env.NEXO_SITE_URL ? new URL(process.env.NEXO_SITE_URL).host : null;

export default {
  // Config options...
  // Server-side render by default, to enable SPA mode set this to `false`
  ssr: true,
  allowedActionOrigins: siteHost ? [siteHost] : [],
} satisfies Config;
