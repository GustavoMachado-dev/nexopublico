/** Escapa texto para conteúdo e atributos XML (sitemaps, feeds). */
export function escaparXml(texto: string): string {
  return texto.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&apos;" })[c]!);
}

/** Data W3C (AAAA-MM-DD) de um instante ISO, para lastmod. */
export function dataW3c(iso: string): string {
  return new Date(iso).toISOString().slice(0, 10);
}
