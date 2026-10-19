/*
 * Cache das respostas dos loaders no navegador. Voltar para uma página, desfazer um filtro ou repetir uma
 * busca não chama o servidor de novo (nem gasta o limite de requisições da API) por alguns minutos.
 *
 * Fica em memória e no sessionStorage: dura enquanto a aba estiver aberta, sobrevive a um recarregamento
 * e não vaza para outras abas. Os dados são públicos (dados abertos da Câmara), por isso não são
 * criptografados: a chave teria de ficar no próprio navegador, ao alcance de quem lesse o cache.
 *
 * Só para loaders que devolvem JSON simples: nada de promises (streaming) nem respostas provisórias
 * (202, "buscando na Câmara"), que precisam ser pedidas de novo.
 */

const TTL_MS = 2 * 60_000;
const MAXIMO = 60;
const PREFIXO = "nexo:cache:";

type Entrada = { expira: number; dados: unknown };

const memoria = new Map<string, Entrada>();

// Ao abrir a aba, descarta o que venceu desde a última visita.
try {
  const agora = Date.now();
  for (const chave of Object.keys(sessionStorage)) {
    if (!chave.startsWith(PREFIXO)) continue;
    const entrada = JSON.parse(sessionStorage.getItem(chave) ?? "null") as Entrada | null;
    if (!entrada || entrada.expira <= agora) sessionStorage.removeItem(chave);
  }
} catch {
  // No servidor não há sessionStorage; no navegador, pode estar bloqueado.
}

/**
 * Corpo do `clientLoader` com cache. A rota passa os próprios argumentos (para o tipo dos dados vir do
 * seu loader) e um nome, porque o layout e a aba filha respondem pela mesma URL:
 * `export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("frentes", args);`
 */
export async function comCache<T>(rota: string, { request, serverLoader }: { request: Request; serverLoader: () => Promise<T> }) {
  const url = new URL(request.url);
  const chave = `${PREFIXO}${rota}:${url.pathname}${url.search}`;
  const guardada = ler(chave);
  if (guardada) return guardada.dados as T;

  // Erros não entram no cache: o ErrorBoundary mostra e "Tentar de novo" chama o servidor.
  const dados = await serverLoader();
  gravar(chave, { expira: Date.now() + TTL_MS, dados });
  return dados;
}

function ler(chave: string): Entrada | null {
  const agora = Date.now();
  let entrada = memoria.get(chave) ?? null;
  if (!entrada) {
    try {
      const texto = sessionStorage.getItem(chave);
      entrada = texto ? (JSON.parse(texto) as Entrada) : null;
    } catch {
      entrada = null; // sessionStorage bloqueado (modo privado) ou entrada corrompida
    }
  }
  if (!entrada || entrada.expira <= agora) {
    apagar(chave);
    return null;
  }
  // Reinsere no fim: o Map fica em ordem do uso mais antigo para o mais recente.
  memoria.delete(chave);
  memoria.set(chave, entrada);
  return entrada;
}

function gravar(chave: string, entrada: Entrada) {
  memoria.set(chave, entrada);
  while (memoria.size > MAXIMO) apagar(memoria.keys().next().value!);
  try {
    sessionStorage.setItem(chave, JSON.stringify(entrada));
  } catch {
    // Cota cheia ou storage bloqueado: limpa o que é nosso e segue só com a memória.
    limparStorage();
  }
}

function apagar(chave: string) {
  memoria.delete(chave);
  try {
    sessionStorage.removeItem(chave);
  } catch {
    // sem storage, só a memória
  }
}

function limparStorage() {
  try {
    for (const chave of Object.keys(sessionStorage)) if (chave.startsWith(PREFIXO)) sessionStorage.removeItem(chave);
  } catch {
    // sem storage, só a memória
  }
}
