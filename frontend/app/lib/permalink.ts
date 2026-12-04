/**
 * Permalink: the address that shows the same content tomorrow. Several pages have default values that change
 * over time (current legislative term, most recent year); a link without those parameters, cited today, would
 * show different content later. So the permalink carries the current URL's parameters plus the effective values
 * the page used in place of the missing ones, in alphabetical order.
 *
 * Used in citations and embedded charts. The canonical address (PageMeta) is something else: it has no
 * parameters, because it is what search engines index.
 *
 * @module ~/lib/permalink
 * @layer shared
 */

/** Values a page used in place of missing URL parameters (current legislative term, most recent year). */
export type Effective = Record<string, string | number | null | undefined>;

/**
 * Permanent address of a page: its path with the current parameters plus the effective values, sorted.
 *
 * @param siteUrl - Public address of the site.
 * @param path - The page's path.
 * @param current - Parameters of the current URL; those present in the URL take precedence.
 * @param effective - Values the page used in place of the missing parameters (e.g. { legislatura: 57 }).
 */
export function permalink(siteUrl: string, path: string, current: URLSearchParams, effective: Effective = {}): string {
  const parameters = new URLSearchParams();
  const keys = new Set([...current.keys(), ...Object.keys(effective)]);
  for (const key of [...keys].sort()) {
    const fromUrl = current.getAll(key).filter((v) => v !== "");
    const values = fromUrl.length > 0 ? fromUrl : [effective[key]].filter((v) => v != null && v !== "").map(String);
    for (const v of values) parameters.append(key, v);
  }
  const query = parameters.toString();
  return `${siteUrl}${path}${query ? `?${query}` : ""}`;
}
