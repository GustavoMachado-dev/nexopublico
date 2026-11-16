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
const MAX = 60;
const PREFIX = "nexo:cache:";

type CacheEntry = { expira: number; dados: unknown };

const memory = new Map<string, CacheEntry>();

// Ao abrir a aba, descarta o que venceu desde a última visita.
try {
  const now = Date.now();
  for (const key of Object.keys(sessionStorage)) {
    if (!key.startsWith(PREFIX)) continue;
    const entry = JSON.parse(sessionStorage.getItem(key) ?? "null") as CacheEntry | null;
    if (!entry || entry.expira <= now) sessionStorage.removeItem(key);
  }
} catch {
  // No servidor não há sessionStorage; no navegador, pode estar bloqueado.
}

/**
 * Corpo do `clientLoader` com cache. A rota passa os próprios argumentos (para o tipo dos dados vir do
 * seu loader) e um nome, porque o layout e a aba filha respondem pela mesma URL:
 * `export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("frentes", args);`
 */
export async function withCache<T>(route: string, { request, serverLoader }: { request: Request; serverLoader: () => Promise<T> }) {
  const url = new URL(request.url);
  const key = `${PREFIX}${route}:${url.pathname}${url.search}`;
  const stored = read(key);
  if (stored) return stored.dados as T;

  // Erros não entram no cache: o ErrorBoundary mostra e "Tentar de novo" chama o servidor.
  const data = await serverLoader();
  persist(key, { expira: Date.now() + TTL_MS, dados: data });
  return data;
}

function read(key: string): CacheEntry | null {
  const now = Date.now();
  let entry = memory.get(key) ?? null;
  if (!entry) {
    try {
      const text = sessionStorage.getItem(key);
      entry = text ? (JSON.parse(text) as CacheEntry) : null;
    } catch {
      entry = null; // sessionStorage bloqueado (modo privado) ou entrada corrompida
    }
  }
  if (!entry || entry.expira <= now) {
    remove(key);
    return null;
  }
  // Reinsere no fim: o Map fica em ordem do uso mais antigo para o mais recente.
  memory.delete(key);
  memory.set(key, entry);
  return entry;
}

function persist(key: string, entry: CacheEntry) {
  memory.set(key, entry);
  while (memory.size > MAX) remove(memory.keys().next().value!);
  try {
    sessionStorage.setItem(key, JSON.stringify(entry));
  } catch {
    // Cota cheia ou storage bloqueado: limpa o que é nosso e segue só com a memória.
    clearStorage();
  }
}

function remove(key: string) {
  memory.delete(key);
  try {
    sessionStorage.removeItem(key);
  } catch {
    // sem storage, só a memória
  }
}

function clearStorage() {
  try {
    for (const key of Object.keys(sessionStorage)) if (key.startsWith(PREFIX)) sessionStorage.removeItem(key);
  } catch {
    // sem storage, só a memória
  }
}
