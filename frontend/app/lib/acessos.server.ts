import { postarInterno } from "./api.server";

/*
 * Contagem de requisições dos arquivos que não são páginas (rotas de app/arquivos/): imagens de prévia,
 * sitemaps e feeds. A API deduz a plataforma pelo User-Agent (imagem, sitemap) e aceita só os feeds conhecidos;
 * nada identifica quem pediu. Sem esperar, como a contagem de visitas: a resposta não depende do registro.
 */

export type TipoAcesso = "imagem" | "sitemap" | "feed";

export function registrarAcesso(request: Request, tipo: TipoAcesso, detalhe?: string) {
  void postarInterno("/interno/acessos", {
    tipo,
    detalhe,
    userAgent: (request.headers.get("User-Agent") ?? "").slice(0, 512),
  }).catch(() => {});
}
