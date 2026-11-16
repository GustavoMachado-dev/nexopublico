import type { ShouldRevalidateFunctionArgs } from "react-router";

/*
 * No modo framework com SSR, o React Router recarrega todos os loaders ativos a cada navegação. Aqui
 * os dados só mudam com a URL, e cada recarga gasta o limite de requisições da API; por isso as rotas
 * recarregam só quando o que elas usam muda.
 */

/** Recarrega quando muda o caminho ou a busca (ou num recarregamento explícito). */
export function ifUrlChanged({ currentUrl, nextUrl, defaultShouldRevalidate, formMethod }: ShouldRevalidateFunctionArgs) {
  if (formMethod && formMethod !== "GET") return defaultShouldRevalidate;
  if (currentUrl.href === nextUrl.href) return defaultShouldRevalidate;
  return currentUrl.pathname !== nextUrl.pathname || currentUrl.search !== nextUrl.search;
}

/** Para layouts: recarrega quando mudam os parâmetros da rota ou um dos parâmetros de busca indicados. */
export function ifChanged(args: ShouldRevalidateFunctionArgs, searchParameters: readonly string[] = []) {
  const { currentUrl, nextUrl, currentParams, nextParams, defaultShouldRevalidate } = args;
  if (currentUrl.href === nextUrl.href) return defaultShouldRevalidate;
  const routeChanged = Object.keys({ ...currentParams, ...nextParams }).some((k) => currentParams[k] !== nextParams[k]);
  const searchChanged = searchParameters.some(
    (p) => currentUrl.searchParams.getAll(p).join() !== nextUrl.searchParams.getAll(p).join(),
  );
  return routeChanged || searchChanged;
}
