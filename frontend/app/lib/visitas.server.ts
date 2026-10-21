import { ipDoVisitante, postarInterno } from "./api.server";
import { config } from "./config.server";

/*
 * Contagem de visitas, feita no servidor do site (funciona sem JavaScript). Cada página servida com sucesso é
 * enviada à API com o IP e o User-Agent; a API só usa os dois para o hash do dia e não guarda nenhum deles.
 * Vão junto o Referer, só quando aponta para outro site (a API grava só o host, como origem da visita), e o
 * tipo: 'incorporado' nas páginas de /incorporar/ (gráficos exibidos em outro site), 'pagina' nas demais.
 *
 * Conta: GET com resposta 200 de documento (HTML) ou de navegação (.data). Não conta: pré-carregamentos (Purpose /
 * Sec-Purpose: prefetch), erros, redirecionamentos, páginas reabertas do cache do navegador (não chegam aqui) e
 * as rotas de recurso de app/arquivos/ (robots, sitemap, imagens, feeds), que o middleware raiz também vê.
 */

export async function contarVisita(request: Request, proxima: () => Promise<Response>): Promise<Response> {
  const resposta = await proxima();
  if (config.interno && deveContar(request, resposta)) {
    // Sem esperar: a página não depende do registro, e uma falha aqui não pode afetá-la.
    void postarInterno("/interno/visitas", {
      ip: ipDoVisitante(request),
      userAgent: (request.headers.get("User-Agent") ?? "").slice(0, 512),
      referer: refererExterno(request),
      tipo: new URL(request.url).pathname.startsWith("/incorporar/") ? "incorporado" : "pagina",
    }).catch(() => {});
  }
  return resposta;
}

/** O Referer, se aponta para outro site; a navegação dentro do site não é origem. */
function refererExterno(request: Request): string | undefined {
  const referer = request.headers.get("Referer");
  if (!referer) return undefined;
  try {
    const proprio = new URL(config.siteUrl ?? request.url).host;
    return new URL(referer).host === proprio ? undefined : referer.slice(0, 2048);
  } catch {
    return undefined;
  }
}

function deveContar(request: Request, resposta: Response) {
  if (request.method !== "GET" || resposta.status !== 200) return false;
  const documento = (resposta.headers.get("Content-Type") ?? "").startsWith("text/html");
  if (!documento && !new URL(request.url).pathname.endsWith(".data")) return false;
  const proposito = `${request.headers.get("Purpose") ?? ""} ${request.headers.get("Sec-Purpose") ?? ""}`;
  return !/prefetch|prerender/i.test(proposito);
}
