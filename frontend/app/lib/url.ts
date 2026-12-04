import { data } from "react-router";

/**
 * State in the URL: every filter, sort order and page lives in the search parameters, so the link can be
 * copied and shared.
 *
 * @module ~/lib/url
 * @layer shared
 */

/** Search parameter changes: null, undefined, "" and false remove the parameter; arrays repeat it. */
export type Changes = Record<string, string | number | boolean | null | undefined | (string | number)[]>;

/**
 * Applies the changes to the current parameters and returns the new "?a=1&b=2" (or "" if nothing is left).
 * An empty or null value removes the parameter. Any change other than the page goes back to page 1.
 */
export function withParameters(current: URLSearchParams, changes: Changes): string {
  const newValue = new URLSearchParams(current);
  for (const [key, value] of Object.entries(changes)) {
    newValue.delete(key);
    for (const v of Array.isArray(value) ? value : [value]) {
      if (v != null && v !== "" && v !== false) newValue.append(key, String(v));
    }
  }
  if (!("pagina" in changes)) newValue.delete("pagina");
  const text = newValue.toString();
  return text ? `?${text}` : "";
}

/** Only the parameters the API accepts on that endpoint (repeated ones, like tipo=PL&tipo=PEC, are kept). */
export function select(parameters: URLSearchParams, keys: readonly string[]): URLSearchParams {
  const output = new URLSearchParams();
  for (const key of keys) {
    for (const value of parameters.getAll(key)) {
      if (value.trim() !== "") output.append(key, value.trim());
    }
  }
  return output;
}

/**
 * Path and search of the requested page, the same on document load and on client-side navigation. On navigation,
 * the loader receives "/conta/perfil.data?_routes=..." (and "/_root.data" for "/"): without this, comparisons with
 * the path fail and a redirect to the page itself never ends.
 */
export function pageAddress(request: Request): { path: string; search: string } {
  const url = new URL(request.url);
  const path = url.pathname === "/_root.data" ? "/" : url.pathname.replace(/\.data$/, "");
  url.searchParams.delete("_routes");
  return { path: path, search: url.search };
}

/** Positive integer from the parameter, or undefined if missing or invalid. */
export function integer(value: string | null | undefined): number | undefined {
  if (value == null || value.trim() === "") return undefined;
  const n = Number(value);
  return Number.isInteger(n) && n > 0 ? n : undefined;
}

/** Numeric id from a route parameter; 404 if it is not a number. */
export function routeId(value: string | undefined): number {
  const n = integer(value);
  if (n === undefined) throw data({ title: "Não encontrado" }, { status: 404 });
  return n;
}

/**
 * External address coming from the data (Chamber), only if it is http or https; otherwise undefined and the link
 * is not shown. React blocks `javascript:`, but not `data:` or other schemes.
 */
export function externalLink(value: string | null | undefined): string | undefined {
  if (!value) return undefined;
  try {
    const url = new URL(value);
    return url.protocol === "http:" || url.protocol === "https:" ? url.href : undefined;
  } catch {
    return undefined;
  }
}
