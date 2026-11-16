import { postInternal } from "./api.server";

/*
 * Contagem de requisições dos arquivos que não são páginas (rotas de app/arquivos/): imagens de prévia,
 * sitemaps e feeds. A API deduz a plataforma pelo User-Agent (imagem, sitemap) e aceita só os feeds conhecidos;
 * nada identifica quem pediu. Sem esperar, como a contagem de visitas: a resposta não depende do registro.
 */

export type AccessKind = "imagem" | "sitemap" | "feed";

export function recordAccess(request: Request, kind: AccessKind, detail?: string) {
  void postInternal("/interno/acessos", {
    tipo: kind,
    detalhe: detail,
    userAgent: (request.headers.get("User-Agent") ?? "").slice(0, 512),
  }).catch(() => {});
}
