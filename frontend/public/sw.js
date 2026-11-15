/*
 * Service worker do NexoPúblico (PWA). Objetivo: tornar o app instalável e dar um fallback offline, sem
 * guardar dados dinâmicos (que mudam com as cargas). Estratégia:
 *   - navegação (documentos): rede primeiro; sem conexão, mostra /offline.html;
 *   - estáticos com hash, fontes, marca e ícones: cache primeiro, atualizando em segundo plano;
 *   - o resto (ex.: .data de navegação, chamadas internas): rede, sem cache.
 * Trocar CACHE invalida tudo do anterior (ver 'activate').
 */
const CACHE = "nexo-v1";
const ESTATICOS = ["/offline.html", "/marca/emblema.webp", "/icons/icon.svg", "/apple-touch-icon.png", "/favicon.ico"];

self.addEventListener("install", (evento) => {
  evento.waitUntil(caches.open(CACHE).then((c) => c.addAll(ESTATICOS)).then(() => self.skipWaiting()));
});

self.addEventListener("activate", (evento) => {
  evento.waitUntil(
    caches.keys()
      .then((chaves) => Promise.all(chaves.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

self.addEventListener("fetch", (evento) => {
  const req = evento.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  // Documentos (navegação): rede primeiro; offline, a página de fallback.
  if (req.mode === "navigate") {
    evento.respondWith(fetch(req).catch(() => caches.match("/offline.html")));
    return;
  }

  // Estáticos: cache primeiro, com atualização em segundo plano (stale-while-revalidate).
  const estatico = /\/(assets|marca|icons|fontes)\//.test(url.pathname) || /\.(woff2?|png|webp|svg|ico|css|js)$/.test(url.pathname);
  if (estatico) {
    evento.respondWith(
      caches.match(req).then((cacheado) => {
        const rede = fetch(req).then((resp) => {
          if (resp.ok) {
            const copia = resp.clone();
            caches.open(CACHE).then((c) => c.put(req, copia));
          }
          return resp;
        }).catch(() => cacheado);
        return cacheado || rede;
      }),
    );
  }
  // Demais requisições: deixa seguir para a rede, sem interceptar.
});
