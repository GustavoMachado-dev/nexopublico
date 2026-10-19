import { ipDoVisitante, postarInterno } from "./api.server";
import { config } from "./config.server";

/*
 * Contagem de visitas, feita no servidor do site (funciona sem JavaScript). Cada página servida com sucesso é
 * enviada à API com o IP e o User-Agent; a API só usa os dois para o hash do dia e não guarda nenhum deles.
 *
 * Conta: GET com resposta 200 de documento ou de navegação (.data). Não conta: pré-carregamentos (Purpose /
 * Sec-Purpose: prefetch), erros, redirecionamentos e páginas reabertas do cache do navegador (não chegam aqui).
 */

export async function contarVisita(request: Request, proxima: () => Promise<Response>): Promise<Response> {
  const resposta = await proxima();
  if (config.interno && deveContar(request, resposta)) {
    // Sem esperar: a página não depende do registro, e uma falha aqui não pode afetá-la.
    void postarInterno("/interno/visitas", {
      ip: ipDoVisitante(request),
      userAgent: (request.headers.get("User-Agent") ?? "").slice(0, 512),
    }).catch(() => {});
  }
  return resposta;
}

function deveContar(request: Request, resposta: Response) {
  if (request.method !== "GET" || resposta.status !== 200) return false;
  const proposito = `${request.headers.get("Purpose") ?? ""} ${request.headers.get("Sec-Purpose") ?? ""}`;
  return !/prefetch|prerender/i.test(proposito);
}
