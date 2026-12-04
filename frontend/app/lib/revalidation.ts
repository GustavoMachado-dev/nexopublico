import type { ShouldRevalidateFunctionArgs } from "react-router";

/*
 * In framework mode with SSR, React Router revalidates every active loader on each navigation. Here
 * the data only changes with the URL, and each revalidation spends the API's request limit; so routes
 * revalidate only when what they use changes.
 *
 * @module ~/lib/revalidation
 * @layer presentation
 */

/** Revalidates when the path or the search changes (or on an explicit reload). */
export function ifUrlChanged({ currentUrl, nextUrl, defaultShouldRevalidate, formMethod }: ShouldRevalidateFunctionArgs) {
  if (formMethod && formMethod !== "GET") return defaultShouldRevalidate;
  if (currentUrl.href === nextUrl.href) return defaultShouldRevalidate;
  return currentUrl.pathname !== nextUrl.pathname || currentUrl.search !== nextUrl.search;
}

/** For layouts: revalidates when the route parameters or one of the given search parameters change. */
export function ifChanged(args: ShouldRevalidateFunctionArgs, searchParameters: readonly string[] = []) {
  const { currentUrl, nextUrl, currentParams, nextParams, defaultShouldRevalidate } = args;
  if (currentUrl.href === nextUrl.href) return defaultShouldRevalidate;
  const routeChanged = Object.keys({ ...currentParams, ...nextParams }).some((k) => currentParams[k] !== nextParams[k]);
  const searchChanged = searchParameters.some(
    (p) => currentUrl.searchParams.getAll(p).join() !== nextUrl.searchParams.getAll(p).join(),
  );
  return routeChanged || searchChanged;
}
