/**
 * XML helpers for the feeds and sitemaps: escaping and W3C dates.
 *
 * @module ~/lib/xml
 * @layer shared
 */

/** Escapes text for XML content and attributes (sitemaps, feeds). */
export function escapeXml(text: string): string {
  return text.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&apos;" })[c]!);
}

/** W3C date (YYYY-MM-DD) of an ISO instant, for lastmod. */
export function w3cDate(iso: string): string {
  return new Date(iso).toISOString().slice(0, 10);
}
