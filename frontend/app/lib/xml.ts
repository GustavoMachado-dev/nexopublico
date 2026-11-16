/** Escapa texto para conteúdo e atributos XML (sitemaps, feeds). */
export function escapeXml(text: string): string {
  return text.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&apos;" })[c]!);
}

/** Data W3C (AAAA-MM-DD) de um instante ISO, para lastmod. */
export function w3cDate(iso: string): string {
  return new Date(iso).toISOString().slice(0, 10);
}
